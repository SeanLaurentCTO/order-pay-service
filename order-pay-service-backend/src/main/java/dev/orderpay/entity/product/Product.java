package dev.orderpay.entity.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    /** 套餐还是附加服务（V5）。 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductKind kind;

    /** 档位 1–3，前端的档位样式只跟着它走；附加服务为 null（V5）。 */
    private Integer tier;

    /** 一句话定位（V5）。 */
    @Column(nullable = false)
    private String tagline;

    /** 用量说明，例如"每天约 300 次对话"；附加服务可为 null（V5）。 */
    private String quotaText;

    /** 功能清单，按显示顺序排列，存为 JSON 数组（V5）。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> features;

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

    public ProductKind getKind() {
        return kind;
    }

    public Integer getTier() {
        return tier;
    }

    public String getTagline() {
        return tagline;
    }

    public String getQuotaText() {
        return quotaText;
    }

    public List<String> getFeatures() {
        return features;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
