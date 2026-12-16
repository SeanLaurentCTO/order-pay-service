package dev.orderpay.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Stripe 配置，对应 application.yml 里的 app.stripe.*，写法和 JwtProperties 一样。
 *
 * @param secretKey  后端调用 Stripe API 的密钥，来自 .env 的 STRIPE_SECRET_KEY
 * @param successUrl 付款完成后浏览器跳转的地址
 * @param cancelUrl  用户在支付页点击返回后跳转的地址
 * @param sessionTtl 支付页有效期，Stripe 允许 30 分钟到 24 小时（决定 3A：30 分钟）
 * @param webhookSecret 校验 Webhook 签名的密钥，来自 .env 的 STRIPE_WEBHOOK_SECRET；本地由 stripe listen 生成
 */
@ConfigurationProperties("app.stripe")
public record StripeProperties(String secretKey, String successUrl, String cancelUrl, Duration sessionTtl, String webhookSecret) {

    private static final String TEST_KEY_PREFIX = "sk_test_";
    private static final String WEBHOOK_SECRET_PREFIX = "whsec_";

    // 启动检查：只接受测试密钥。误填正式密钥（sk_live_）或没有配置时，项目直接启动失败。
    // 错误信息里不打印密钥本身。
    public StripeProperties {
        if (secretKey == null || !secretKey.startsWith(TEST_KEY_PREFIX)) {
            throw new IllegalArgumentException(
                    "STRIPE_SECRET_KEY must be a Stripe test key starting with " + TEST_KEY_PREFIX);
        }
        if (webhookSecret == null || !webhookSecret.startsWith(WEBHOOK_SECRET_PREFIX)) {
            throw new IllegalArgumentException(
                    "STRIPE_WEBHOOK_SECRET must be set and start with " + WEBHOOK_SECRET_PREFIX);
        }
        if (successUrl == null || successUrl.isBlank() || cancelUrl == null || cancelUrl.isBlank()) {
            throw new IllegalArgumentException("app.stripe.success-url and cancel-url must be set");
        }
        if (sessionTtl == null || sessionTtl.compareTo(Duration.ofMinutes(30)) < 0
                || sessionTtl.compareTo(Duration.ofHours(24)) > 0) {
            throw new IllegalArgumentException("app.stripe.session-ttl must be between 30m and 24h");
        }
    }

    /** 打印配置时隐藏密钥。 */
    @Override
    public String toString() {
        return "StripeProperties[secretKey=***, webhookSecret=***, successUrl=" + successUrl
                + ", cancelUrl=" + cancelUrl + ", sessionTtl=" + sessionTtl + "]";
    }
}