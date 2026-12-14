package dev.orderpay.controller;

import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.response.OrderResponse;
import dev.orderpay.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 订单接口。全部需要登录：/api/orders 属于 SecurityConfig 里的 anyRequest().authenticated()。
 */
@RestController
@RequestMapping("/api/orders")
class OrderController {

    private final OrderService orderService;

    OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * 下单，成功返回 201 Created。
     *
     * <p>@Valid 触发请求体校验，失败时由 GlobalExceptionHandler 返回 400 和字段错误列表。
     * 用户 id 取自 token 的 sub，和 UserController 的做法一样。
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateOrderRequest request) {
        return orderService.create(Long.valueOf(jwt.getSubject()), request);
    }
}
