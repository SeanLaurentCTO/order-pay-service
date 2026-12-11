package dev.orderpay.entity.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 订单明细，对应 order_items 表。一个订单有一行或多行明细。
 *
 * <p>明细只能通过 {@link Order} 的方法创建和修改，所以构造方法和修改方法都不是 public，
 * 这样订单总价不会和明细对不上。
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 所属订单，对应外键 order_id。
     * LAZY：查询明细时不会自动把订单也查出来，需要时才查。
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private Order order;

    /** 只保存商品 id，不关联 Product 实体：商品名和价格已经存了快照，不需要再查商品表。 */
    @Column(nullable = false, updatable = false)
    private Long productId;

    /** 下单时的商品名快照。商品以后改名，已下的订单不受影响。 */
    @Column(nullable = false)
    private String productName;

    /** 下单时的单价快照，单位：分。商品以后改价，已下的订单不受影响。 */
    @Column(nullable = false)
    private long unitPrice;

    @Column(nullable = false)
    private int quantity;

    /** 本行金额 = 单价 × 数量，单位：分。 */
    @Column(nullable = false)
    private long lineAmount;

    protected OrderItem() {
    }

    OrderItem(Order order, OrderItemDraft draft) {
        this.order = order;
        this.productId = draft.productId();
        update(draft);
    }

    /** 用新的数据覆盖本行：数量、商品名和单价都按最新的数据重新计算。 */
    void update(OrderItemDraft draft) {
        if (draft.quantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        this.productName = draft.productName();
        this.unitPrice = draft.unitPrice();
        this.quantity = draft.quantity();
        // multiplyExact：结果超出 long 范围时抛出异常，而不是悄悄溢出成错误的金额
        this.lineAmount = Math.multiplyExact(draft.unitPrice(), (long) draft.quantity());
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public long getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getLineAmount() {
        return lineAmount;
    }
}
