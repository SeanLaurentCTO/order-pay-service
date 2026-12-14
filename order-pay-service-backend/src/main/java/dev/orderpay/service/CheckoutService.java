package dev.orderpay.service;
import dev.orderpay.response.CheckoutResponse;

/** 发起支付。 */
public interface CheckoutService {

    /**
     * 为当前用户的订单创建 Stripe 支付页面。已有未过期的支付页时，返回原来的链接。
     *
     * @throws dev.orderpay.exception.NotFoundException 订单不存在或属于别人（404）
     * @throws dev.orderpay.exception.ConflictException 订单不是 PENDING，或支付正在创建中（409）
     */
    CheckoutResponse checkout(Long userId, Long orderId);
}
