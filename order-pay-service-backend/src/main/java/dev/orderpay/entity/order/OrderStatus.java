package dev.orderpay.entity.order;

/**
 * 订单状态，以字符串形式存入 orders.status 列。
 *
 * <pre>
 * PENDING（待支付） ──取消──→ CANCELLED（已取消）
 *        └──支付成功（M3 由支付回调设置）──→ PAID（已支付）
 * </pre>
 *
 * <p>状态只能按上图变化，规则写在 {@link Order} 的方法里。
 */
public enum OrderStatus {
    PENDING,
    PAID,
    CANCELLED
}
