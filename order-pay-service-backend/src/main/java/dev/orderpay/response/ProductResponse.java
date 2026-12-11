package dev.orderpay.response;

import dev.orderpay.entity.product.Product;

/**
 * 返回给前端的商品数据。
 *
 * <p>不直接返回 Product 实体：只暴露前端需要的字段，表结构变化也不会影响接口。
 *
 * @param id       商品 id，下单时使用
 * @param name     商品名
 * @param price    单价，单位：分。例如 1900 表示 19.00，前端显示时除以 100
 * @param currency 币种，例如 USD
 */
public record ProductResponse(Long id, String name, long price, String currency) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getPrice(), product.getCurrency());
    }
}
