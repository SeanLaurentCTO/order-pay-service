package dev.orderpay.controller;

import dev.orderpay.service.StripeWebhookService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 接收 Stripe 的 Webhook 通知。
 *
 * <p>这个接口不需要登录（Stripe 不会带我们的 token），身份靠签名验证。
 * @Hidden：不在 Swagger 里显示，它只给 Stripe 调用。
 */
@Hidden
@RestController
@RequestMapping("/api/webhooks")
class StripeWebhookController {

    private final StripeWebhookService webhookService;

    StripeWebhookController(StripeWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    /**
     * @RequestBody String：拿到的是原始请求体字符串，不经过 Jackson 解析，签名验证才能通过。
     * 缺少 Stripe-Signature 请求头时，Spring 直接返回 400。
     *
     * <p>返回状态码的含义（Stripe 只看状态码）：
     * 200 = 已处理或重复事件，不用再发；400 = 签名错误，重发也没用；500 = 处理出错，请稍后重发。
     */
    @PostMapping("/stripe")
    ResponseEntity<Void> handle(@RequestBody String payload,
                                @RequestHeader("Stripe-Signature") String signatureHeader) {
        webhookService.handle(payload, signatureHeader);
        return ResponseEntity.ok().build();
    }
}
