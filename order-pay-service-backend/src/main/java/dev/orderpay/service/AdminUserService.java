package dev.orderpay.service;

import dev.orderpay.response.AdminUserDetailResponse;
import dev.orderpay.response.PageResponse;
import dev.orderpay.response.UserResponse;

/** 管理员用户查询，只读。 */
public interface AdminUserService {

    /** 所有用户，按 id 升序；email 不为空时只返回邮箱包含它的用户。 */
    PageResponse<UserResponse> search(String email, int page, int size);

    /** 用户详情和订单统计。用户不存在时 404。 */
    AdminUserDetailResponse get(Long userId);
}
