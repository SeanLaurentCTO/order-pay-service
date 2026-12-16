package dev.orderpay.service;

import dev.orderpay.request.AdminOrderFilter;
import dev.orderpay.response.AdminOrderDetailResponse;
import dev.orderpay.response.AdminOrderSummaryResponse;
import dev.orderpay.response.PageResponse;

/**
 * 管理员订单查询，只读。
 *
 * <p>和 OrderService 分开：用户查询必须带归属条件，管理员查询不能带。
 * 分开写，用户这边的归属校验就不会被一个 if 写错而绕过。
 */
public interface AdminOrderService {

    /** 按可选条件查询所有用户的订单，最新的在前。from 必须早于 to，否则 400。 */
    PageResponse<AdminOrderSummaryResponse> search(AdminOrderFilter filter, int page, int size);

    /** 任意订单的详情，含支付记录。订单不存在时 404。 */
    AdminOrderDetailResponse get(Long orderId);
}
