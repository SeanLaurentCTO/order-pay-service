package dev.orderpay.controller;

import dev.orderpay.request.CreateOrderRequest;
import dev.orderpay.request.UpdateOrderRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import dev.orderpay.response.OrderResponse;
import dev.orderpay.service.CheckoutService;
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
// 用户订单分页查询 imports
import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.response.OrderSummaryResponse;
import dev.orderpay.response.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
// 订单支付 imports
import dev.orderpay.response.CheckoutResponse;
import dev.orderpay.service.CheckoutService;

/**
 * 订单接口。全部需要登录：/api/orders 属于 SecurityConfig 里的 anyRequest().authenticated()。
 */
@RestController
@RequestMapping("/api/orders")
class OrderController {

    private final OrderService orderService;
    private final CheckoutService checkoutService;

    OrderController(OrderService orderService, CheckoutService checkoutService) {
        this.orderService = orderService;
        this.checkoutService = checkoutService;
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

    /**
     * 我的订单列表：GET /api/orders?status=PENDING&page=0&size=20
     *
     * <p>参数上的 @Min/@Max 由 Spring MVC 自带的方法校验执行，超出范围返回 400（决定 3A）。
     * 注意：类上不要加 @Validated，否则会再触发一套校验，抛出的异常会落到 500。
     *
     * <p>status 可选（决定 2A），传了不存在的值（如 status=FOO）会因为无法转换成枚举而返回 400。
     */
    @GetMapping
    PageResponse<OrderSummaryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderService.listMine(Long.valueOf(jwt.getSubject()), status, page, size);
    }

    /** 我的订单详情：GET /api/orders/{id}。别人的订单返回 404。 */
    @GetMapping("/{id}")
    OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return orderService.getMine(Long.valueOf(jwt.getSubject()), id);
    }

    /**
     * 修改订单：PUT /api/orders/{id}
     *
     * <p>PUT 表示整体替换：请求体里的明细就是修改后的全部明细，没写的商品会被移除。
     * 请求体必须带上次读到的 version（决定 2A）。
     */
    @PutMapping("/{id}")
    OrderResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                         @Valid @RequestBody UpdateOrderRequest request) {
        return orderService.update(Long.valueOf(jwt.getSubject()), id, request);
    }

    /**
     * 取消订单：DELETE /api/orders/{id}
     *
     * <p>不会物理删除，只把状态改为 CANCELLED。返回 200 和订单数据，而不是 204：订单仍然存在，
     * 前端拿到最新状态，不用再查一次。重复取消同样返回 200（决定 3A）。
     */
    @DeleteMapping("/{id}")
    OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return orderService.cancel(Long.valueOf(jwt.getSubject()), id);
    }

    /**
     * 为订单创建支付页面：POST /api/orders/{id}/checkout
     *
     * <p>返回 200 而不是 201：已有未过期的支付页时，返回的是原来那个，并没有新建资源。
     */
    @PostMapping("/{id}/checkout")
    CheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return checkoutService.checkout(Long.valueOf(jwt.getSubject()), id);
    }
}
