package dev.orderpay.entity.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 商品，对应 products 表。
 *
 * <p>目前只有种子数据（V2 脚本插入），没有管理接口，所以只提供 getter，不提供修改方法。
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** 单价，单位：分。例如 19.00 美元存为 1900。 */
    @Column(nullable = false)
    private long price;

    /** 币种，例如 USD。 */
    @Column(nullable = false)
    private String currency;

    /** 是否在售。下架（false）的商品不能下单，但旧订单仍然保留它的记录。 */
    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** JPA 要求实体有无参构造方法；设为 protected，避免业务代码创建不完整的对象。 */
    protected Product() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
