package dev.orderpay.entity.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 已收到的 Stripe 事件。
 *
 * <p>写入不用 save()，而是用 StripeEventRepository.insertIgnore()（原因见那里的注释）。
 * 这个实体主要让 Hibernate 能核对表结构，以后也可以用它查询事件记录。
 */
@Entity
@Table(name = "stripe_events")
public class StripeEvent {

    /** Stripe 的事件 id（evt_...），由 Stripe 生成，不是自增主键。 */
    @Id
    @Column(name = "event_id")
    private String eventId;

    @Column(nullable = false, length = 100)
    private String type;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected StripeEvent() {
    }

    public String getEventId() {
        return eventId;
    }

    public String getType() {
        return type;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}