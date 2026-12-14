package dev.orderpay.service;

import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.response.OrderResponse;

public interface OrderService {

    /**
     * 为当前用户下单。
     *
     * @param userId 来自 token 的 sub，不来自请求体
     */
    OrderResponse create(Long userId, CreateOrderRequest request);

}
