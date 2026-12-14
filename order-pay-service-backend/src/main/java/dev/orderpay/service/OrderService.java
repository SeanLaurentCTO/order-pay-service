package dev.orderpay.service;

import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.response.OrderResponse;
import dev.orderpay.response.OrderSummaryResponse;
import dev.orderpay.response.PageResponse;

public interface OrderService {

    /**
     * 为当前用户下单。
     *
     * @param userId 来自 token 的 sub，不来自请求体
     */
    OrderResponse create(Long userId, CreateOrderRequest request);

    /**
     * 当前用户的订单列表，最新的在前。
     *
     * @param status 为 null 时返回全部状态
     * @param page   页码，从 0 开始
     * @param size   每页条数
     */
    PageResponse<OrderSummaryResponse> listMine(Long userId, OrderStatus status, int page, int size);

    /** 当前用户的订单详情。订单不存在或属于别人时，都抛出 NotFoundException（404）。 */
    OrderResponse getMine(Long userId, Long orderId);

}
