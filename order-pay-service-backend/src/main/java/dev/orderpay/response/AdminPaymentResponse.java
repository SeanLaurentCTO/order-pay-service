package dev.orderpay.response;

import dev.orderpay.entity.payment.Payment;
import dev.orderpay.entity.payment.PaymentStatus;
import java.time.Instant;

/**
 * 管理员看到的一次支付尝试。
 *
 * <p>stripeSessionId、paymentIntentId 可以直接拿到 Stripe 后台搜索，用来排查
 * "用户说付了钱但订单没变"之类的问题。
 * 不返回 checkoutUrl：管理员不需要支付链接，少暴露一项就少一分风险。
 */
public record AdminPaymentResponse(
        Long id,
        PaymentStatus status,
        long amount,
        String currency,
        String stripeSessionId,
        String paymentIntentId,
        Instant expiresAt,
        Instant createdAt,
        Instant updatedAt) {

    public static AdminPaymentResponse from(Payment payment) {
        return new AdminPaymentResponse(
                payment.getId(),
                payment.getStatus(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStripeSessionId(),
                payment.getPaymentIntentId(),
                payment.getExpiresAt(),
                payment.getCreatedAt(),
                payment.getUpdatedAt());
    }
}
