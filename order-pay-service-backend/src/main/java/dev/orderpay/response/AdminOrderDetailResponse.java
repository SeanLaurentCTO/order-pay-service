package dev.orderpay.response;

import dev.orderpay.entity.order.Order;
import dev.orderpay.entity.payment.Payment;
import java.util.List;

/**
 * 管理员看到的订单详情：订单本身（复用用户的 OrderResponse）+ 下单用户 + 全部支付记录（决定 3A）。
 *
 * <p>JSON 结构：{ "userId": 1, "order": { ... }, "payments": [ ... ] }
 * 复用 OrderResponse，订单字段以后有变化时，用户和管理员两边自动一致。
 */
public record AdminOrderDetailResponse(
        Long userId,
        OrderResponse order,
        List<AdminPaymentResponse> payments) {

    /** 会读取 order 的明细（懒加载），必须在事务内调用。 */
    public static AdminOrderDetailResponse from(Order order, List<Payment> payments) {
        return new AdminOrderDetailResponse(
                order.getUserId(),
                OrderResponse.from(order),
                payments.stream().map(AdminPaymentResponse::from).toList());
    }
}
