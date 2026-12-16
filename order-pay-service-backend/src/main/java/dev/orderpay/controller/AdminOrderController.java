package dev.orderpay.controller;

import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.request.AdminOrderFilter;
import dev.orderpay.response.AdminOrderDetailResponse;
import dev.orderpay.response.AdminOrderSummaryResponse;
import dev.orderpay.response.PageResponse;
import dev.orderpay.service.AdminOrderService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员订单接口，只读：只有查询，没有修改和删除。
 *
 * <p>权限不在这里检查：SecurityConfig 里 /api/admin/** 要求 hasRole("ADMIN")，
 * 普通用户的请求在过滤器链里就被拒绝（403），到不了这个类。
 * 和 OrderController 一样，类上不要加 @Validated。
 */
@RestController
@RequestMapping("/api/admin/orders")
class AdminOrderController {

    private final AdminOrderService adminOrderService;

    AdminOrderController(AdminOrderService adminOrderService) {
        this.adminOrderService = adminOrderService;
    }

    /**
     * GET /api/admin/orders?status=PAID&userId=1&orderNo=ORD-...&from=2026-12-01T00:00:00Z&to=...&page=0&size=20
     *
     * <p>所有筛选条件都可选（决定 1A）。时间用 ISO-8601 格式，末尾 Z 表示 UTC。
     * 格式不对（如 from=yesterday）或 status 不存在时，类型转换失败，返回 400。
     */
    @GetMapping
    PageResponse<AdminOrderSummaryResponse> search(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @Min(1) Long userId,
            @RequestParam(required = false) @Size(max = 32) String orderNo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        AdminOrderFilter filter = new AdminOrderFilter(status, userId, orderNo, from, to);
        return adminOrderService.search(filter, page, size);
    }

    /** GET /api/admin/orders/{id}：任意订单的详情，含支付记录。 */
    @GetMapping("/{id}")
    AdminOrderDetailResponse get(@PathVariable Long id) {
        return adminOrderService.get(id);
    }
}
