package dev.orderpay.entity.product;

/**
 * 商品类型，以字符串形式存入 products.kind 列（V5）。
 *
 * <ul>
 *   <li>PLAN：套餐档位，有 tier，前端放进档位对比表</li>
 *   <li>ADDON：附加服务（例如上手辅导），没有 tier，单独展示</li>
 * </ul>
 */
public enum ProductKind {
    PLAN,
    ADDON
}
