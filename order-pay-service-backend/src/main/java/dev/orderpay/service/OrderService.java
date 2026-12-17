package dev.orderpay.service;

import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.request.UpdateOrderRequest;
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

    /**
     * 修改当前用户的待支付订单：整体替换明细和备注，按商品当前价格重新计算。
     * 有进行中的支付页时，先让它失效。
     *
     * @throws dev.orderpay.exception.ConflictException 订单不是 PENDING、version 不一致、已付款、支付处理中（409）
     */
    OrderResponse update(Long userId, Long orderId, UpdateOrderRequest request);

    /**
     * 取消当前用户的订单。已取消的订单再次取消返回当前状态，不报错（决定 3A）。
     * 有进行中的支付页时，先让它失效。
     */
    OrderResponse cancel(Long userId, Long orderId);

}
