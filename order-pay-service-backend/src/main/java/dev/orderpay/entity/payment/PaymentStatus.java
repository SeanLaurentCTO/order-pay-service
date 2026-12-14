package dev.orderpay.entity.payment;

/**
 * 支付状态。
 *
 * <pre>
 * CREATED ──(Stripe 创建 session 成功)──> OPEN ──(Webhook: 付款成功)──> PAID
 *                                          ├──(过期)──────────────────> EXPIRED
 *                                          └──(Webhook: 异步付款失败)──> FAILED
 * </pre>
 *
 * CREATED 表示数据库已有记录、但还没拿到 Stripe 的支付链接。
 * 如果调用 Stripe 之后程序崩溃，记录会停在 CREATED，重试时复用它。
 */
public enum PaymentStatus {
    CREATED,
    OPEN,
    PAID,
    EXPIRED,
    FAILED
}