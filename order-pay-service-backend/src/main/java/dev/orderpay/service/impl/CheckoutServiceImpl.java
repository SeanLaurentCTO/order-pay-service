package dev.orderpay.service.impl;

import dev.orderpay.config.StripeProperties;
import dev.orderpay.dao.OrderRepository;
import dev.orderpay.dao.PaymentRepository;
import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.entity.payment.Payment;
import dev.orderpay.entity.payment.PaymentStatus;
import dev.orderpay.exception.ConflictException;
import dev.orderpay.exception.NotFoundException;
import dev.orderpay.gateway.StripeGateway;
import dev.orderpay.gateway.StripeGateway.CheckoutSessionData;
import dev.orderpay.response.CheckoutResponse;
import dev.orderpay.service.CheckoutService;
import dev.orderpay.service.PaymentSettlementService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 创建支付，分四段执行：
 *
 * <pre>
 * ⓪ 核对（修复 1）：上一次支付按时间已过期时，先向 Stripe 确认真实状态
 *    短事务读 → 事务外查询 Stripe → 短事务写
 * ① 事务一：锁订单 → 校验 → 复用或新建支付记录（CREATED）
 * ② 事务外：调用 Stripe 创建支付页
 * ③ 事务二：保存链接，支付记录改为 OPEN
 * </pre>
 *
 * <p>用 TransactionTemplate 手动划分事务边界：一个方法里有多段独立的事务，
 * 中间夹着网络调用，@Transactional 做不到。
 */
@Service
public class CheckoutServiceImpl implements CheckoutService {

    /** "进行中"的支付状态。 */
    private static final List<PaymentStatus> IN_PROGRESS = List.of(PaymentStatus.CREATED, PaymentStatus.OPEN);

    /**
     * CREATED 记录在这段时间内，认为另一个请求正在调用 Stripe。
     * 比 Stripe SDK 的默认读取超时（80 秒）更长，避免把还在进行中的请求当成已崩溃。
     */
    private static final Duration CREATING_TIMEOUT = Duration.ofMinutes(2);

    /**
     * Stripe 要求过期时间至少在 30 分钟之后。请求到达 Stripe 需要时间，多留 1 分钟余量，
     * 避免因网络延迟导致差值略小于 30 分钟而被拒绝。
     */
    private static final Duration EXPIRY_BUFFER = Duration.ofMinutes(1);

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final StripeGateway stripe;
    private final StripeProperties properties;
    private final TransactionTemplate tx;
    private final PaymentSettlementService settlement;

    CheckoutServiceImpl(OrderRepository orders, PaymentRepository payments, StripeGateway stripe,
                        StripeProperties properties, TransactionTemplate tx,
                        PaymentSettlementService settlement) {
        this.orders = orders;
        this.payments = payments;
        this.stripe = stripe;
        this.properties = properties;
        this.tx = tx;
        this.settlement = settlement;
    }

    /** 第①段的结果：要么直接返回已有的支付页，要么带着调用 Stripe 所需的数据继续。 */
    private record Prepared(CheckoutResponse existing, StripeGateway.SessionRequest request) {
    }

    /** 第⓪段找到的、需要向 Stripe 核对的支付。 */
    private record StalePayment(Long userId, Long orderId, Long paymentId, String sessionId) {
    }

    @Override
    public CheckoutResponse checkout(Long userId, Long orderId) {
        // ⓪ 核对上一次支付的真实状态（修复 1）
        reconcileStalePayment(userId, orderId);

        // ① 事务一
        Prepared prepared = tx.execute(status -> prepare(userId, orderId));
        if (prepared.existing() != null) {
            return prepared.existing();  // 决定 2A：已有未过期的支付页，返回原链接
        }

        // ② 事务外调用 Stripe：不占用数据库连接，也不持有订单行锁
        StripeGateway.SessionResult session = stripe.createCheckoutSession(prepared.request());

        // ③ 事务二
        return tx.execute(status -> {
            Payment payment = payments.findById(prepared.request().paymentId()).orElseThrow();
            // 防御性检查：Stripe 算出的总价必须等于订单金额，不一致说明有 bug，宁可失败也不让用户付错钱
            if (session.amountTotal() != payment.getAmount()) {
                throw new IllegalStateException("Stripe amount " + session.amountTotal()
                        + " does not match payment amount " + payment.getAmount());
            }
            payment.open(session.id(), session.url(), session.expiresAt());
            return CheckoutResponse.from(payment);
        });
    }

    /**
     * 第⓪段：上一次支付按我们的时钟已过期时，不在本地推测，而是先问 Stripe。
     *
     * <p>场景：用户付了款，但 Webhook 没送到（服务器宕机、网络故障、本地 CLI 没开），
     * 数据库里的支付仍是 OPEN。如果直接按时间把它标为 EXPIRED 再创建新支付页，用户就可能付第二次钱。
     */
    private void reconcileStalePayment(Long userId, Long orderId) {
        // ⓪-a 短事务：找"OPEN 但按时间已过期"的支付，没有就不需要核对
        StalePayment stale = tx.execute(status -> findStalePayment(userId, orderId));
        if (stale == null) {
            return;
        }

        // ⓪-b 事务外查询 Stripe。失败时抛出 PaymentProviderException → 502，
        //      不知道真相就停止，不会继续创建新的支付页
        CheckoutSessionData session = stripe.retrieveCheckoutSession(stale.sessionId());

        // ⓪-c 短事务：按 Stripe 的真实状态更新本地数据
        tx.executeWithoutResult(status -> applyStripeState(stale, session));
    }

    /** ⓪-a：订单不存在 → 404；订单不是 PENDING → 不核对，交给第①段返回 409。 */
    private StalePayment findStalePayment(Long userId, Long orderId) {
        Order order = orders.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        if (order.getStatus() != OrderStatus.PENDING) {
            return null;
        }
        Instant now = Instant.now();
        return payments.findFirstByOrderIdAndStatusInOrderByIdDesc(orderId, IN_PROGRESS)
                .filter(payment -> payment.getStatus() == PaymentStatus.OPEN && !payment.isUsableAt(now))
                .map(payment -> new StalePayment(userId, orderId, payment.getId(), payment.getStripeSessionId()))
                .orElse(null);
    }

    /**
     * ⓪-c：按 Stripe 的回复更新。
     *
     * <pre>
     * complete + paid   → 通知丢了，当场补上：支付和订单改为 PAID（第①段随后返回 409"订单已付款"）
     * complete + unpaid → 钱还在路上（银行转账等），保持 OPEN（第①段返回 409"正在处理中"）
     * expired           → 确实过期，经过核实后标为 EXPIRED（第①段正常创建新支付页）
     * open              → Stripe 说还能用（我们的时钟偏快），保持不变（第①段返回 409）
     * </pre>
     */
    private void applyStripeState(StalePayment stale, CheckoutSessionData session) {
        // 先锁订单：和同一订单的其他 checkout 请求排队，避免两个请求同时核对同一笔支付
        orders.findWithLockByIdAndUserId(stale.orderId(), stale.userId()).orElseThrow();
        Payment payment = payments.findById(stale.paymentId()).orElseThrow();
        if (payment.getStatus() != PaymentStatus.OPEN) {
            return;  // 查询 Stripe 期间，Webhook 或另一个请求已经处理过了
        }
        switch (session.status()) {
            case "complete" -> {
                if ("paid".equals(session.paymentStatus())) {
                    settlement.settlePaid(payment, session);  // 和 Webhook 走同一段逻辑
                }
            }
            case "expired" -> payment.expire();
            default -> {
                // "open"：保持不变
            }
        }
    }

    private Prepared prepare(Long userId, Long orderId) {
        // SELECT ... FOR UPDATE：同一订单的并发请求在这里排队
        Order order = orders.findWithLockByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ConflictException("Only pending orders can be paid, this order is " + order.getStatus());
        }

        Instant now = Instant.now();
        Optional<Payment> current = payments.findFirstByOrderIdAndStatusInOrderByIdDesc(orderId, IN_PROGRESS);
        if (current.isPresent()) {
            Payment payment = current.get();
            if (payment.isUsableAt(now)) {
                return new Prepared(CheckoutResponse.from(payment), null);
            }
            if (payment.getStatus() == PaymentStatus.OPEN) {
                // 修复 1：不再在本地按时间作废。第⓪段已经向 Stripe 核对过，
                // 还停在 OPEN 说明付款正在处理中，或 Stripe 认为支付页仍有效，不能再生成新的支付页
                throw new ConflictException("The previous payment is still being processed, please retry later");
            } else if (payment.getCreatedAt().isAfter(now.minus(CREATING_TIMEOUT))) {
                throw new ConflictException("Payment is being created, please retry shortly");
            } else {
                payment.abandon();  // CREATED 停留太久：上次调用 Stripe 时崩溃了
            }
        }

        // 新建支付记录。IDENTITY 主键在 save 时立即插入，所以马上就能拿到 id，用于幂等键
        Payment payment = payments.save(new Payment(order.getId(), order.getTotalAmount(), order.getCurrency()));

        // 在事务内读取明细（懒加载），转换成普通 record，事务结束后仍可使用
        List<StripeGateway.LineItem> lines = order.getItems().stream()
                .map(item -> new StripeGateway.LineItem(item.getProductName(), item.getUnitPrice(), item.getQuantity()))
                .toList();

        return new Prepared(null, new StripeGateway.SessionRequest(
                payment.getId(), order.getId(), order.getOrderNo(), order.getCurrency(),
                lines, now.plus(properties.sessionTtl()).plus(EXPIRY_BUFFER)));
    }
}
