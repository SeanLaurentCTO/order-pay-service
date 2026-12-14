package dev.orderpay.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 下单请求里的一行：只有商品 id 和数量。
 *
 * <p>没有价格字段：价格只从数据库读取。前端即使多传 price，Jackson 也会忽略。
 */
public record OrderItemRequest(
        @NotNull Long productId,
        @NotNull @Min(1) @Max(99) Integer quantity) {
}