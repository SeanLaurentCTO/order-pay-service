package dev.orderpay.response;

import dev.orderpay.entity.product.Product;
import dev.orderpay.entity.product.ProductKind;
import java.util.List;

/**
 * 返回给前端的商品数据。
 *
 * <p>不直接返回 Product 实体：只暴露前端需要的字段，表结构变化也不会影响接口。
 *
 * @param id        商品 id，下单时使用
 * @param name      商品名
 * @param price     单价，单位：分。例如 1900 表示 19.00，前端显示时除以 100
 * @param currency  币种，例如 USD
 * @param kind      PLAN（套餐档位）或 ADDON（附加服务）
 * @param tier      档位 1–3，前端按它决定档位样式；附加服务为 null
 * @param tagline   一句话定位
 * @param quotaText 用量说明，例如"每天约 300 次对话"；可能为 null
 * @param features  功能清单，按显示顺序排列
 */
public record ProductResponse(
        Long id,
        String name,
        long price,
        String currency,
        ProductKind kind,
        Integer tier,
        String tagline,
        String quotaText,
        List<String> features) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getCurrency(),
                product.getKind(),
                product.getTier(),
                product.getTagline(),
                product.getQuotaText(),
                List.copyOf(product.getFeatures()));
    }
}
