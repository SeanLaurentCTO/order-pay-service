package dev.orderpay.response;

import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderStatus;
import java.time.Instant;

/**
 * 管理员订单列表里的一行。比用户的摘要多一个 userId（决定 2A：只显示 id，不连接 users 表）。
 * 同样不读取明细，一页订单只需要一次查询。
 */
public record AdminOrderSummaryResponse(
        Long id,
        String orderNo,
        Long userId,
        OrderStatus status,
        long totalAmount,
        String currency,
        Instant createdAt,
        Instant paidAt) {

    public static AdminOrderSummaryResponse from(Order order) {
        return new AdminOrderSummaryResponse(
                order.getId(),
                order.getOrderNo(),
                order.getUserId(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt(),
                order.getPaidAt());
    }
}
