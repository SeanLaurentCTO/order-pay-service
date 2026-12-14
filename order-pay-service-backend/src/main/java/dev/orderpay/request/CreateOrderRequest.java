package dev.orderpay.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;


/**
 * 下单请求。
 *
 * <p>没有 userId 字段：订单属于谁由 token 决定，请求体无法替别人下单。
 *
 * <p>List<@Valid @NotNull OrderItemRequest>：注解写在泛型里，表示对列表里的每一项都做校验。
 * 不加 @Valid 的话，OrderItemRequest 上的 @Min/@Max 不会生效。
 */
public record CreateOrderRequest(
        @NotEmpty @Size(max = 20) List<@Valid @NotNull OrderItemRequest> items,
        @Size(max = 500) String note) {
}