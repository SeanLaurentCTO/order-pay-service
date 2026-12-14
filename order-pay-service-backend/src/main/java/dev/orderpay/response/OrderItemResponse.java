package dev.orderpay.response;

import dev.orderpay.entity.order.OrderItem;

/** 订单里的一行明细。productName、unitPrice 是下单时的快照，商品以后改价也不受影响。金额单位：分。 */
public record OrderItemResponse(
        Long productId, String productName, long unitPrice, int quantity, long lineAmount) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(item.getProductId(), item.getProductName(),
                item.getUnitPrice(), item.getQuantity(), item.getLineAmount());
    }
}