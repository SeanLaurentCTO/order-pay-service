package dev.orderpay.response;

import dev.orderpay.entity.user.Role;
import dev.orderpay.entity.user.User;
import java.time.Instant;

/**
 * 管理员看到的用户详情：基本信息加订单统计。不包含密码哈希。
 *
 * @param orderCount     全部订单数
 * @param paidOrderCount 已支付订单数
 */
public record AdminUserDetailResponse(
        Long id,
        String email,
        Role role,
        Instant createdAt,
        long orderCount,
        long paidOrderCount) {

    public static AdminUserDetailResponse from(User user, long orderCount, long paidOrderCount) {
        return new AdminUserDetailResponse(
                user.getId(), user.getEmail(), user.getRole(), user.getCreatedAt(), orderCount, paidOrderCount);
    }
}
