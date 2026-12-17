package dev.orderpay.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 修改订单请求：整体替换明细和备注。
 *
 * <p>version 是客户端上次读到的订单版本号（决定 2A）。和数据库里的不一致，说明这期间订单被改过，
 * 返回 409，让用户刷新后重新修改，而不是悄悄覆盖别人的修改（"更新丢失"）。
 *
 * <p>items 和 note 的校验规则和下单一致。
 */
public record UpdateOrderRequest(
        @NotEmpty @Size(max = 20) List<@Valid @NotNull OrderItemRequest> items,
        @Size(max = 500) String note,
        @NotNull @Min(0) Long version) {
}
