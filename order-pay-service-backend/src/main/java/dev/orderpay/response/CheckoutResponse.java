package dev.orderpay.response;

import dev.orderpay.entity.payment.Payment;
import java.time.Instant;


/** 创建支付的结果。前端拿到 checkoutUrl 后跳转过去。 */
public record CheckoutResponse(Long paymentId, String checkoutUrl, Instant expiresAt) {

    public static CheckoutResponse from(Payment payment) {
        return new CheckoutResponse(payment.getId(), payment.getCheckoutUrl(), payment.getExpiresAt());
    }
}
