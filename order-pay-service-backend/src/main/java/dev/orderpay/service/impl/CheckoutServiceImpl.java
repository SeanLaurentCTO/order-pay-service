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
import dev.orderpay.response.CheckoutResponse;
import dev.orderpay.service.CheckoutService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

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

    CheckoutServiceImpl(OrderRepository orders, PaymentRepository payments, StripeGateway stripe,
                        StripeProperties properties, TransactionTemplate tx) {
        this.orders = orders;
        this.payments = payments;
        this.stripe = stripe;
        this.properties = properties;
        this.tx = tx;
    }

    /** 第①段的结果：要么直接返回已有的支付页，要么带着调用 Stripe 所需的数据继续。 */
    private record Prepared(CheckoutResponse existing, StripeGateway.SessionRequest request) {
    }

    @Override
    public CheckoutResponse checkout(Long userId, Long orderId) {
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
                payment.expire();   // OPEN 但已过期，作废后创建新的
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
