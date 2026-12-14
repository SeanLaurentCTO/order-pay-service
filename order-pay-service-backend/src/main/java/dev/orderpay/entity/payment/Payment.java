package dev.orderpay.entity.payment;

import dev.orderpay.exception.ConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 一次支付尝试，对应 Stripe 的一个 Checkout Session。
 *
 * <p>和 Order 一样，没有 setter，状态只能通过业务方法改变。
 * orderId 只存 id，不建立 @ManyToOne 关联：支付只需要知道属于哪个订单，不需要加载订单对象。
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, updatable = false)
    private long amount;

    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "stripe_session_id")
    private String stripeSessionId;

    @Column(name = "checkout_url", length = 2048)
    private String checkoutUrl;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "payment_intent_id")
    private String paymentIntentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * 供 JPA 使用。
     */
    protected Payment() {
    }

    /**
     * 新建一条支付记录，状态为 CREATED。金额和币种是订单当时的快照。
     */
    public Payment(Long orderId, long amount, String currency) {
        this.orderId = orderId;
        this.amount = amount;
        this.currency = currency;
        this.status = PaymentStatus.CREATED;
        this.createdAt = now();
        this.updatedAt = this.createdAt;
    }

    /**
     * Stripe 创建 session 成功后调用：保存链接，状态改为 OPEN。
     */
    public void open(String stripeSessionId, String checkoutUrl, Instant expiresAt) {
        if (status != PaymentStatus.CREATED) {
            throw new ConflictException("Only created payments can be opened, this payment is " + status);
        }
        this.stripeSessionId = stripeSessionId;
        this.checkoutUrl = checkoutUrl;
        this.expiresAt = expiresAt.truncatedTo(ChronoUnit.MICROS);
        this.status = PaymentStatus.OPEN;
        touch();
    }

    /**
     * 支付页已过期：OPEN → EXPIRED。
     *
     * <p>明天的 Webhook 会收到 Stripe 的过期通知；在那之前，创建新支付时如果发现旧的已经过期，也会调用它。
     */
    public void expire() {
        if (status != PaymentStatus.OPEN) {
            throw new ConflictException("Only open payments can expire, this payment is " + status);
        }
        this.status = PaymentStatus.EXPIRED;
        touch();
    }

    /**
     * 放弃一条卡在 CREATED 的记录：CREATED → FAILED。
     *
     * <p>调用 Stripe 时程序崩溃，记录会一直停在 CREATED。超过一定时间后，
     * 创建新支付时会调用它，把旧记录作废。
     */
    public void abandon() {
        if (status != PaymentStatus.CREATED) {
            throw new ConflictException("Only created payments can be abandoned, this payment is " + status);
        }
        this.status = PaymentStatus.FAILED;
        touch();
    }

    /**
     * 支付页是否还能使用：状态为 OPEN，且还没到过期时间。用于决定 2A：返回原来的链接。
     */
    public boolean isUsableAt(Instant time) {
        return status == PaymentStatus.OPEN && expiresAt != null && expiresAt.isAfter(time);
    }

    private void touch() {
        this.updatedAt = now();
    }

    /**
     * 数据库 DATETIME(6) 只保存到微秒，提前截断，让内存中的值和数据库一致。
     */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getStripeSessionId() {
        return stripeSessionId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getPaymentIntentId() {
        return paymentIntentId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
