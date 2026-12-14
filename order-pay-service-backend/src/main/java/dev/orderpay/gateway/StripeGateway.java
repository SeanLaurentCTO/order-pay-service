package dev.orderpay.gateway;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import dev.orderpay.config.StripeProperties;
import dev.orderpay.exception.PaymentProviderException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


/**
 * 封装对 Stripe 的调用。业务代码只和这里的几个 record 打交道，不直接接触 Stripe SDK。
 *
 * <p>好处：Stripe SDK 升级或换成别的支付渠道时，只改这个类；写测试时也可以替换成假实现。
 */
@Component
public class StripeGateway {

    private static final Logger log = LoggerFactory.getLogger(StripeGateway.class);

    /** 支付页上的一行商品。 */
    public record LineItem(String name, long unitAmount, int quantity) {
    }

    /** 创建支付页所需的全部数据，都来自数据库里的订单。 */
    public record SessionRequest(
            Long paymentId, Long orderId, String orderNo, String currency,
            List<LineItem> lines, Instant expiresAt) {
    }

    /** Stripe 返回的结果。 */
    public record SessionResult(String id, String url, Instant expiresAt, long amountTotal) {
    }

    private final StripeClient client;
    private final StripeProperties properties;

    StripeGateway(StripeClient client, StripeProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    /**
     * 创建 Checkout Session，也就是 Stripe 托管的支付页面。
     *
//     * <p>这里会访问网络，调用方不能在数据库事务里调用它。
     */
    public SessionResult createCheckoutSession(SessionRequest request) {
        SessionCreateParams.Builder params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)  // 一次性付款（不是订阅）
                // {CHECKOUT_SESSION_ID} 会被 Stripe 替换成真实的 session id
                .setSuccessUrl(properties.successUrl() + "?session_id={CHECKOUT_SESSION_ID}")
                .setCancelUrl(properties.cancelUrl())
                .setExpiresAt(request.expiresAt().getEpochSecond())  // Stripe 使用秒级时间戳
                // 在 Stripe 后台能直接看到订单号，方便对账
                .setClientReferenceId(request.orderNo())
                // 明天的 Webhook 会读取它们，找到对应的订单和支付记录
                .putMetadata("order_id", String.valueOf(request.orderId()))
                .putMetadata("payment_id", String.valueOf(request.paymentId()));

        for (LineItem line : request.lines()) {
            params.addLineItem(SessionCreateParams.LineItem.builder()
                    .setQuantity((long) line.quantity())
                    .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency(request.currency().toLowerCase(Locale.ROOT))  // Stripe 要求小写，如 usd
                            .setUnitAmount(line.unitAmount())                         // 单位：分
                            .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                    .setName(line.name())
                                    .build())
                            .build())
                    .build());
        }

        // 幂等键：同一条支付记录，无论请求多少次，Stripe 只创建一个 session
        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey("checkout-" + request.paymentId())
                .build();

        try {
            Session session = client.v1().checkout().sessions().create(params.build(), options);
            return new SessionResult(
                    session.getId(),
                    session.getUrl(),
                    Instant.ofEpochSecond(session.getExpiresAt()),
                    session.getAmountTotal());
        } catch (StripeException e) {
            // 只记录 Stripe 的请求 id 和错误码，方便到 Stripe 后台查日志；不打印密钥和请求内容
            log.warn("Failed to create Stripe checkout session: paymentId={}, requestId={}, code={}",
                    request.paymentId(), e.getRequestId(), e.getCode());
            throw new PaymentProviderException("Payment provider is unavailable, please retry", e);
        }
    }
}
