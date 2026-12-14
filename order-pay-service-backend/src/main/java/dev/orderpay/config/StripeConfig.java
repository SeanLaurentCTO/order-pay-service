package dev.orderpay.config;
import com.stripe.StripeClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 创建 Stripe 客户端 Bean。
 *
 * <p>用 StripeClient 实例，而不是旧写法 Stripe.apiKey = "..."。旧写法是全局静态变量，
 * 所有代码共用、测试时也不好替换；实例由 Spring 管理，需要的地方注入即可。
 *
 * <p>创建客户端时不会访问网络，密钥是否有效要到第一次调用 API 时才知道。
 */
@Configuration
class StripeConfig {

    @Bean
    StripeClient stripeClient(StripeProperties properties) {
        return new StripeClient(properties.secretKey());
    }
}