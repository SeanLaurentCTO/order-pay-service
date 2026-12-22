package dev.orderpay.controller;

import dev.orderpay.response.AdminUserDetailResponse;
import dev.orderpay.response.PageResponse;
import dev.orderpay.response.UserResponse;
import dev.orderpay.service.AdminUserService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员用户接口，只读。权限由 SecurityConfig 的 /api/admin/** 规则保证（非管理员 403）。
 * 和 AdminOrderController 一样，类上不要加 @Validated。
 */
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController {

    private final AdminUserService adminUserService;

    AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    /** GET /api/admin/users?email=alice&page=0&size=20：email 可选，按邮箱片段筛选。 */
    @GetMapping
    PageResponse<UserResponse> search(
            @RequestParam(required = false) @Size(max = 254) String email,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return adminUserService.search(email, page, size);
    }

    /** GET /api/admin/users/{id}：用户详情和订单统计。 */
    @GetMapping("/{id}")
    AdminUserDetailResponse get(@PathVariable Long id) {
        return adminUserService.get(id);
    }
}
