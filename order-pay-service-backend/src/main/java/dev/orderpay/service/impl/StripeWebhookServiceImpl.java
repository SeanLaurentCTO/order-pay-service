package dev.orderpay.service.impl;

import dev.orderpay.dao.OrderRepository;
import dev.orderpay.dao.PaymentRepository;
import dev.orderpay.dao.StripeEventRepository;
import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.entity.payment.Payment;
import dev.orderpay.entity.payment.PaymentStatus;
import dev.orderpay.gateway.StripeGateway;
import dev.orderpay.gateway.StripeGateway.CheckoutSessionData;
import dev.orderpay.gateway.StripeGateway.WebhookEvent;
import dev.orderpay.service.StripeWebhookService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Webhook 处理，两层幂等：
 *
 * <pre>
 * 第一层：stripe_events 按事件 id 去重 → 同一个事件只处理一次
 * 第二层：带状态条件的更新            → 不同事件、乱序到达也不会把状态改错
 * </pre>
 *
 * <p>整个方法在一个事务里：去重记录和订单更新一起提交，或者一起回滚。
 * 出错时抛出异常 → 返回 500 → 事件记录也被回滚 → Stripe 重发时还能重新处理。
 */
@Service
public class StripeWebhookServiceImpl implements StripeWebhookService {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookServiceImpl.class);

    private static final String SESSION_COMPLETED = "checkout.session.completed";
    private static final String ASYNC_PAYMENT_SUCCEEDED = "checkout.session.async_payment_succeeded";
    private static final String ASYNC_PAYMENT_FAILED = "checkout.session.async_payment_failed";
    private static final String SESSION_EXPIRED = "checkout.session.expired";

    private final StripeGateway stripe;
    private final StripeEventRepository events;
    private final PaymentRepository payments;
    private final OrderRepository orders;

    StripeWebhookServiceImpl(StripeGateway stripe, StripeEventRepository events,
                             PaymentRepository payments, OrderRepository orders) {
        this.stripe = stripe;
        this.events = events;
        this.payments = payments;
        this.orders = orders;
    }

    @Override
    @Transactional
    public void handle(String payload, String signatureHeader) {
        // ① 验证签名。失败时抛出 BadRequestException → 400，此时还没有写任何数据
        WebhookEvent event = stripe.parseWebhookEvent(payload, signatureHeader);

        // ② 第一层幂等：事件去重
        if (events.insertIgnore(event.id(), event.type(), now()) == 0) {
            log.info("Duplicate Stripe event ignored: {} ({})", event.id(), event.type());
            return;  // 正常返回 → 200，告诉 Stripe 不用再发了
        }

        // ③ 按事件类型处理
        switch (event.type()) {
            case SESSION_COMPLETED -> {
                // 银行转账等延迟到账的方式，completed 时还没收到钱（unpaid），要等 async_payment_succeeded
                if ("paid".equals(event.session().paymentStatus())) {
                    handlePaid(event.session());
                } else {
                    log.info("Checkout session {} completed but not paid yet ({})",
                            event.session().id(), event.session().paymentStatus());
                }
            }
            case ASYNC_PAYMENT_SUCCEEDED -> handlePaid(event.session());
            case ASYNC_PAYMENT_FAILED -> handleFailed(event.session());
            case SESSION_EXPIRED -> handleExpired(event.session());
            default -> log.debug("Stripe event {} ({}) recorded, no action needed", event.id(), event.type());
        }
    }

    /** 付款成功：支付 → PAID，订单 PENDING → PAID。 */
    private void handlePaid(CheckoutSessionData session) {
        Optional<Payment> found = findPayment(session);
        if (found.isEmpty()) {
            return;
        }
        Payment payment = found.get();

        // 核对金额和币种：不一致说明有 bug，抛出异常 → 500，不标记为已付款
        if (session.amountTotal() == null || session.amountTotal() != payment.getAmount()
                || !payment.getCurrency().equalsIgnoreCase(session.currency())) {
            log.error("Stripe amount mismatch for payment {}: stripe={} {}, ours={} {}",
                    payment.getId(), session.amountTotal(), session.currency(),
                    payment.getAmount(), payment.getCurrency());
            throw new IllegalStateException("Stripe amount does not match payment " + payment.getId());
        }

        if (!payment.markPaid(session.paymentIntentId())) {
            log.info("Payment {} was already PAID", payment.getId());
        }

        // 第二层幂等：只有 PENDING 的订单会被改为 PAID
        int updated = orders.markPaidIfPending(payment.getOrderId(), now());
        if (updated == 1) {
            log.info("Order {} marked PAID by payment {}", payment.getOrderId(), payment.getId());
            return;
        }

        // 影响 0 行：订单已经是 PAID（正常，比如另一个事件已处理），或者已被取消（需要人工退款）
        Order order = orders.findById(payment.getOrderId()).orElseThrow();
        if (order.getStatus() == OrderStatus.CANCELLED) {
            // 决定 2A：钱确实收到了，支付记为 PAID，订单保持 CANCELLED，等待人工退款
            log.warn("Order {} is CANCELLED but payment {} was paid ({}), manual refund required",
                    order.getId(), payment.getId(), session.paymentIntentId());
        } else {
            log.info("Order {} was already {}", order.getId(), order.getStatus());
        }
    }

    /** 异步付款失败：支付 OPEN → FAILED，订单保持 PENDING，用户可以重新支付。 */
    private void handleFailed(CheckoutSessionData session) {
        findPayment(session).ifPresent(payment -> {
            if (payment.markFailed()) {
                log.info("Payment {} marked FAILED", payment.getId());
            }
        });
    }

    /** 支付页过期：只有 OPEN 才改为 EXPIRED。已经 PAID 的不受影响（迟到的过期事件）。 */
    private void handleExpired(CheckoutSessionData session) {
        findPayment(session).ifPresent(payment -> {
            if (payment.getStatus() == PaymentStatus.OPEN) {
                payment.expire();
                log.info("Payment {} marked EXPIRED", payment.getId());
            }
        });
    }

    /**
     * 按 session id 找支付记录。找不到时只记录日志、返回空，最终仍返回 200。
     *
     * <p>什么时候会找不到：调用 Stripe 后程序崩溃，session 创建了，但 id 没来得及保存。
     * 这种 session 的链接没有返回给任何人，不会被付款，过期事件到达时忽略即可。
     */
    private Optional<Payment> findPayment(CheckoutSessionData session) {
        Optional<Payment> payment = payments.findByStripeSessionId(session.id());
        if (payment.isEmpty()) {
            log.warn("No payment found for Stripe checkout session {}", session.id());
        }
        return payment;
    }

    /** 和实体一样截断到微秒，与数据库 DATETIME(6) 一致。 */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
