package dev.orderpay.service;

/** 处理 Stripe 推送的 Webhook 事件。 */
public interface StripeWebhookService {

    /**
     * 验证签名、去重、按事件类型更新支付和订单。
     *
     * @param payload         原始请求体
     * @param signatureHeader 请求头 Stripe-Signature
     */
    void handle(String payload, String signatureHeader);
}
