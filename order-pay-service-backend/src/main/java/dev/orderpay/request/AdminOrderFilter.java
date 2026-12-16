package dev.orderpay.request;

import dev.orderpay.entity.order.OrderStatus;
import java.time.Instant;

/**
 * 管理员查询订单的筛选条件，每一项都可以为 null（表示不按这一项筛选）。
 *
 * <p>时间区间左闭右开：from <= created_at < to。
 * 例如查 12 月 1 日一整天：from=2026-12-01T00:00:00Z，to=2026-12-02T00:00:00Z，
 * 不用纠结 23:59:59.999999 这种边界。
 */
public record AdminOrderFilter(
        OrderStatus status,
        Long userId,
        String orderNo,
        Instant from,
        Instant to) {
}
