package dev.orderpay.gateway;

import com.stripe.StripeClient;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import dev.orderpay.config.StripeProperties;
import dev.orderpay.exception.BadRequestException;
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

    /** 解析后的 Webhook 事件。session 只有 checkout.session.* 类型的事件才有，其他类型为 null。 */
    public record WebhookEvent(String id, String type, CheckoutSessionData session) {
    }

    /** 事件或查询结果里我们需要的 Checkout Session 字段。 */
    public record CheckoutSessionData(
            String id,               // cs_test_...，对应 payments.stripe_session_id
            String status,           // open / complete / expired：支付页本身的状态
            String paymentStatus,    // paid / unpaid / no_payment_required：钱是否到账
            Long amountTotal,        // 单位：分
            String currency,         // 小写，如 usd
            String paymentIntentId) { // pi_...，付款成功后才有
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
     * <p>这里会访问网络，调用方不能在数据库事务里调用它。
     */
    public SessionResult createCheckoutSession(SessionRequest request) {
        SessionCreateParams.Builder params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)  // 一次性付款（不是订阅）
                // 跳回前端时带上订单 id，前端的结果页据此查询订单状态（F4）。
                // {CHECKOUT_SESSION_ID} 会被 Stripe 替换成真实的 session id
                .setSuccessUrl(properties.successUrl() + "?order_id=" + request.orderId()
                        + "&session_id={CHECKOUT_SESSION_ID}")
                .setCancelUrl(properties.cancelUrl() + "?order_id=" + request.orderId())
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

    /**
     * 验证 Webhook 签名并解析事件。
     *
     * <p>Webhook.constructEvent 会用 whsec_ 密钥重新计算签名，和请求头 Stripe-Signature 比较；
     * 同时检查签名里的时间戳，超过 5 分钟的请求会被拒绝，防止别人截获旧请求后重放。
     *
     * <p>payload 必须是原始请求体：哪怕多一个空格，签名都对不上。
     *
     * @throws BadRequestException 签名不正确或请求体不是合法 JSON（400）
     */
    public WebhookEvent parseWebhookEvent(String payload, String signatureHeader) {
        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, properties.webhookSecret());
        } catch (SignatureVerificationException e) {
            log.warn("Rejected Stripe webhook: invalid signature");
            throw new BadRequestException("Invalid Stripe webhook signature");
        } catch (RuntimeException e) {
            // constructEvent 会先解析 JSON 再验签，请求体不是合法 JSON 时抛出 Gson 的运行时异常。
            // Gson 是 Stripe SDK 的运行时依赖，编译时无法直接引用它的异常类，所以这里捕获 RuntimeException。
            log.warn("Rejected Stripe webhook: malformed payload");
            throw new BadRequestException("Invalid Stripe webhook payload");
        }

        // 只有 checkout.session.* 事件需要读取 Session 的内容，其他类型只记录 id 和类型（决定 3A）
        if (!event.getType().startsWith("checkout.session.")) {
            return new WebhookEvent(event.getId(), event.getType(), null);
        }

        Session session = (Session) deserialize(event);
        return new WebhookEvent(event.getId(), event.getType(), toSessionData(session));
    }

    /**
     * 取出事件里的数据对象。
     *
     * <p>Stripe 账户的 API 版本和 SDK 内置的版本不一致时，getObject() 会返回空，
     * 这时改用 deserializeUnsafe() 按 SDK 的模型强制解析。还是失败就抛出异常 → 500，
     * Stripe 会重发；不能悄悄忽略，否则这笔付款就丢了。
     */
    private StripeObject deserialize(Event event) {
        EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
        return deserializer.getObject().orElseGet(() -> {
            try {
                return deserializer.deserializeUnsafe();
            } catch (EventDataObjectDeserializationException e) {
                throw new IllegalStateException("Cannot deserialize Stripe event " + event.getId(), e);
            }
        });
    }

    /**
     * 让支付页立即失效（修改或取消订单前调用），返回该支付页在 Stripe 上的最终状态。
     *
     * <p>Stripe 只能让 open 状态的支付页失效。如果用户刚好付完款（complete），或者支付页早已过期，
     * Stripe 会返回 InvalidRequestException。这时不算出错，而是再查询一次，把真实状态交给调用方判断。
     *
     * <p>这里会访问网络，调用方不能在数据库事务里调用它。
     *
     * @throws PaymentProviderException 网络或 Stripe 故障（502），调用方不知道真相，必须停止
     */
    public CheckoutSessionData expireCheckoutSession(String sessionId) {
        try {
            return toSessionData(client.v1().checkout().sessions().expire(sessionId));
        } catch (InvalidRequestException e) {
            // InvalidRequestException 是 StripeException 的子类，必须写在前面
            log.info("Stripe checkout session {} cannot be expired (code={}), retrieving its current state",
                    sessionId, e.getCode());
            return retrieveCheckoutSession(sessionId);
        } catch (StripeException e) {
            log.warn("Failed to expire Stripe checkout session {}: requestId={}, code={}",
                    sessionId, e.getRequestId(), e.getCode());
            throw new PaymentProviderException("Payment provider is unavailable, please retry", e);
        }
    }

    /**
     * 向 Stripe 查询一个 Checkout Session 的真实状态（修复 1：作废支付前先核实）。
     *
     * <p>这里会访问网络，调用方不能在数据库事务里调用它。
     *
     * @throws PaymentProviderException 查询失败（502）。调用方此时不知道真相，
     *         必须停止，而不是按时间推测、继续创建新的支付页
     */
    public CheckoutSessionData retrieveCheckoutSession(String sessionId) {
        try {
            return toSessionData(client.v1().checkout().sessions().retrieve(sessionId));
        } catch (StripeException e) {
            log.warn("Failed to retrieve Stripe checkout session {}: requestId={}, code={}",
                    sessionId, e.getRequestId(), e.getCode());
            throw new PaymentProviderException("Payment provider is unavailable, please retry", e);
        }
    }

    /** Webhook 解析和主动查询共用：把 SDK 的 Session 转换成我们自己的 record。 */
    private static CheckoutSessionData toSessionData(Session session) {
        return new CheckoutSessionData(
                session.getId(),
                session.getStatus(),
                session.getPaymentStatus(),
                session.getAmountTotal(),
                session.getCurrency(),
                session.getPaymentIntent());
    }
}
