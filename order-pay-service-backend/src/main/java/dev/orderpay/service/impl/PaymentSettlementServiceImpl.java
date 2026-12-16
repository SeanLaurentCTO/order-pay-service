package dev.orderpay.service.impl;

import dev.orderpay.dao.OrderRepository;
import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.payment.Payment;
import dev.orderpay.gateway.StripeGateway.CheckoutSessionData;
import dev.orderpay.service.PaymentSettlementService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentSettlementServiceImpl implements PaymentSettlementService {

    private static final Logger log = LoggerFactory.getLogger(PaymentSettlementServiceImpl.class);

    private final OrderRepository orders;

    PaymentSettlementServiceImpl(OrderRepository orders) {
        this.orders = orders;
    }

    /**
     * Propagation.MANDATORY：必须在已有的事务里调用，没有事务就直接报错。
     * 这段逻辑要和调用方的其他操作（如 Webhook 的事件去重记录）一起提交或一起回滚，
     * 不能自己单独开事务、单独提交。
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void settlePaid(Payment payment, CheckoutSessionData session) {
        // 核对金额和币种：不一致说明有 bug，抛出异常 → 回滚，不标记为已付款
        if (session.amountTotal() == null || session.amountTotal() != payment.getAmount()
                || !payment.getCurrency().equalsIgnoreCase(session.currency())) {
            log.error("Stripe amount mismatch for payment {}: stripe={} {}, ours={} {}",
                    payment.getId(), session.amountTotal(), session.currency(),
                    payment.getAmount(), payment.getCurrency());
            throw new IllegalStateException("Stripe amount does not match payment " + payment.getId());
        }

        // 修复 2 的关键：记下这次是否真的把支付从别的状态改成了 PAID
        boolean newlyPaid = payment.markPaid(session.paymentIntentId());

        // 第二层幂等：只有 PENDING 的订单会被改为 PAID
        int updated = orders.markPaidIfPending(payment.getOrderId(), now());
        if (updated == 1) {
            log.info("Order {} marked PAID by payment {}", payment.getOrderId(), payment.getId());
            return;
        }

        // 影响 0 行，订单不是 PENDING。先区分：是同一笔付款的重复通知，还是另一笔钱？
        if (!newlyPaid) {
            log.info("Payment {} was already PAID, duplicate notification ignored", payment.getId());
            return;
        }

        // 这笔付款是第一次确认，但订单已经不是 PENDING：钱多收了，需要人工退款
        Order order = orders.findById(payment.getOrderId()).orElseThrow();
        switch (order.getStatus()) {
            case CANCELLED -> log.warn(
                    "Order {} is CANCELLED but payment {} was paid ({}), manual refund required",
                    order.getId(), payment.getId(), session.paymentIntentId());
            case PAID -> log.warn(
                    "DUPLICATE PAYMENT: order {} was already paid by another payment, "
                            + "payment {} ({}) must be refunded manually",
                    order.getId(), payment.getId(), session.paymentIntentId());
            default -> log.warn("Payment {} was paid but order {} is {}, please check",
                    payment.getId(), order.getId(), order.getStatus());
        }
    }

    /** 截断到微秒，与数据库 DATETIME(6) 一致。 */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
