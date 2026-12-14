package dev.orderpay.response;

import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderStatus;
import java.time.Instant;

/**
 * 订单列表里的一行摘要，不含明细（决定 1A）。
 *
 * <p>只读取 orders 表自己的字段，不碰懒加载的 items，所以一页订单只需要一次查询，不会出现 N+1。
 * 需要看明细时，调用详情接口 GET /api/orders/{id}。
 */
public record OrderSummaryResponse(
        Long id,
        String orderNo,
        OrderStatus status,
        long totalAmount,
        String currency,
        Instant createdAt,
        Instant paidAt) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNo(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt(),
                order.getPaidAt());
    }
}