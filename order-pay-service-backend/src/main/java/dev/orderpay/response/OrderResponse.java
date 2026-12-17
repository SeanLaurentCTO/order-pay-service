package dev.orderpay.response;
import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.order.OrderStatus;
import java.time.Instant;
import java.util.List;

/**
 * 返回给前端的订单。
 *
 * <p>from() 会读取 order.getItems()（懒加载集合），所以必须在事务内调用。
 * 项目关闭了 open-in-view，事务结束后再读会抛出 LazyInitializationException。
 */
public record OrderResponse(
        Long id,
        String orderNo,
        OrderStatus status,
        long totalAmount,
        String currency,
        String note,
        List<OrderItemResponse> items,
        Instant createdAt,
        Instant paidAt,
        long version) {   // 修改订单时，前端需要把它带回来（决定 2A）

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNo(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getNote(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                order.getCreatedAt(),
                order.getPaidAt(),
                order.getVersion());
    }
}
