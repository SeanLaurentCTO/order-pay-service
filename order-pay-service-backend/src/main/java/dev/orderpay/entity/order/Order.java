package dev.orderpay.entity.order;

import dev.orderpay.exception.BadRequestException;
import dev.orderpay.exception.ConflictException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 订单，对应 orders 表。
 *
 * <p>状态变化的规则写在这个类的方法里（例如 {@link #cancel()}）。状态不对时方法直接抛出异常，
 * 所以无论从哪里修改订单，规则都不会被绕过。service 只负责查数据、调用这些方法和管理事务。
 *
 * <p>没有提供 setter，订单只能通过下面的业务方法修改。
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 对外展示的订单号，例如 ORD-20261211-7F3K9Q，有唯一约束。 */
    @Column(nullable = false, updatable = false)
    private String orderNo;

    /** 下单用户的 id。只存 id，不关联 User 实体：查订单时不需要加载用户信息。 */
    @Column(nullable = false, updatable = false)
    private Long userId;

    /** 不加 @JdbcTypeCode 的话，Hibernate 会期望 MySQL 原生的 ENUM 类型，和表里的 VARCHAR 对不上。 */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private OrderStatus status;

    /** 订单总价，单位：分，等于所有明细的 lineAmount 之和，由 {@link #recalculateTotal()} 维护。 */
    @Column(nullable = false)
    private long totalAmount;

    @Column(nullable = false, updatable = false)
    private String currency;

    private String note;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    /** 支付成功的时间，M3 由支付回调填写。 */
    private Instant paidAt;

    /**
     * 乐观锁版本号。每次更新时 Hibernate 自动检查并加 1：
     * 两个请求同时修改同一个订单时，后提交的那个会失败，而不是悄悄覆盖前一个的修改。
     */
    @Version
    @Column(nullable = false)
    private long version;

    /**
     * 订单明细。
     * mappedBy：外键 order_id 由 OrderItem 一侧维护；
     * cascade = ALL：保存订单时，明细自动一起保存；
     * orphanRemoval：从列表中移除的明细，会自动从数据库删除。
     */
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    /**
     * 创建一个待支付的订单。
     *
     * @param orderNo  订单号
     * @param userId   下单用户
     * @param currency 订单币种，所有明细必须和它一致
     * @param note     备注，可以为空
     * @param drafts   明细，至少一行，同一商品只能出现一次
     */
    public Order(String orderNo, Long userId, String currency, String note, List<OrderItemDraft> drafts) {
        Instant now = now();
        this.orderNo = orderNo;
        this.userId = userId;
        this.currency = currency;
        this.note = note;
        this.status = OrderStatus.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
        replaceItemsInternal(drafts);
    }

    /**
     * 用新的明细整体替换旧明细，并更新备注。只有待支付的订单可以修改。
     *
     * <p>同一商品如果新旧都有，会直接更新原来那一行，而不是先删后加。原因是 Hibernate 提交时
     * 先执行 INSERT、最后才执行 DELETE：先删后加同一商品的话，新行插入时旧行还在，
     * 会违反 (order_id, product_id) 唯一约束。
     */
    public void replaceItems(List<OrderItemDraft> drafts, String note) {
        requirePending("modified");
        replaceItemsInternal(drafts);
        this.note = note;
        touch();
    }

    /** 取消订单。只有待支付的订单可以取消；已取消的订单再取消也会报错。 */
    public void cancel() {
        requirePending("cancelled");
        this.status = OrderStatus.CANCELLED;
        touch();
    }

    private void replaceItemsInternal(List<OrderItemDraft> drafts) {
        if (drafts == null || drafts.isEmpty()) {
            throw new BadRequestException("An order must contain at least one item");
        }
        Set<Long> seen = new HashSet<>();
        for (OrderItemDraft draft : drafts) {
            if (!seen.add(draft.productId())) {
                throw new BadRequestException("Each product may appear only once in an order");
            }
            if (!currency.equals(draft.currency())) {
                throw new BadRequestException("All products in an order must use the same currency");
            }
        }

        Map<Long, OrderItemDraft> wanted = drafts.stream()
                .collect(Collectors.toMap(OrderItemDraft::productId, Function.identity()));
        // 1. 新明细里没有的商品：移除（orphanRemoval 会删除对应的行）
        items.removeIf(item -> !wanted.containsKey(item.getProductId()));
        // 2. 新旧都有的商品：更新原来那一行
        Map<Long, OrderItem> existing = items.stream()
                .collect(Collectors.toMap(OrderItem::getProductId, Function.identity()));
        // 3. 新增的商品：添加新行
        for (OrderItemDraft draft : drafts) {
            OrderItem item = existing.get(draft.productId());
            if (item == null) {
                items.add(new OrderItem(this, draft));
            } else {
                item.update(draft);
            }
        }
        recalculateTotal();
    }

    private void recalculateTotal() {
        long total = 0;
        for (OrderItem item : items) {
            total = Math.addExact(total, item.getLineAmount());
        }
        this.totalAmount = total;
    }

    private void requirePending(String action) {
        if (status != OrderStatus.PENDING) {
            throw new ConflictException("Only pending orders can be " + action + "; this order is " + status);
        }
    }

    /**
     * 每次修改都更新 updatedAt。这样即使只改了明细，订单本身也算被修改，
     * version 会加 1，乐观锁同样能保护明细的修改。
     */
    private void touch() {
        this.updatedAt = now();
    }

    /** 数据库 DATETIME(6) 只保存到微秒，这里提前截断，保证内存里的值和存进数据库的值一致。 */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() {
        return id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public Long getUserId() {
        return userId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public long getVersion() {
        return version;
    }

    /** 返回只读列表，外部不能直接增删明细，只能通过 {@link #replaceItems} 修改。 */
    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
