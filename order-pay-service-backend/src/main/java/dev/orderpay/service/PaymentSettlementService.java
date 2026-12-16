package dev.orderpay.service;

import dev.orderpay.entity.payment.Payment;
import dev.orderpay.gateway.StripeGateway.CheckoutSessionData;

/**
 * 确认一笔支付已经付款。
 *
 * <p>有两个调用方，共用同一段逻辑，避免"一边修了、另一边忘了"：
 * <ul>
 *   <li>StripeWebhookServiceImpl：收到 Stripe 的付款通知</li>
 *   <li>CheckoutServiceImpl 第 0 段：主动向 Stripe 核对，发现通知丢了（修复 1）</li>
 * </ul>
 */
public interface PaymentSettlementService {

    /**
     * 核对金额 → 支付改为 PAID → 订单 PENDING → PAID；订单已取消或已被另一笔付款付清时发出警告（修复 2）。
     * 必须在调用方的事务内执行。
     *
     * @throws IllegalStateException 金额或币种和支付记录不一致（500，事务回滚）
     */
    void settlePaid(Payment payment, CheckoutSessionData session);
}
