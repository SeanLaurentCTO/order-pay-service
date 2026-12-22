package dev.orderpay.service.impl;

import dev.orderpay.dao.OrderRepository;
import dev.orderpay.dao.UserRepository;
import dev.orderpay.entity.order.OrderStatus;
import dev.orderpay.entity.user.User;
import dev.orderpay.exception.NotFoundException;
import dev.orderpay.response.AdminUserDetailResponse;
import dev.orderpay.response.PageResponse;
import dev.orderpay.response.UserResponse;
import dev.orderpay.service.AdminUserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    /** 固定按 id 升序：id 唯一，翻页时不会重复或遗漏 */
    private static final Sort BY_ID = Sort.by(Sort.Direction.ASC, "id");

    private final UserRepository users;
    private final OrderRepository orders;

    AdminUserServiceImpl(UserRepository users, OrderRepository orders) {
        this.users = users;
        this.orders = orders;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String email, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, BY_ID);
        var result = (email == null || email.isBlank())
                ? users.findAll(pageable)
                : users.findByEmailContaining(email.trim(), pageable);
        return PageResponse.from(result.map(UserResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserDetailResponse get(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));
        return AdminUserDetailResponse.from(
                user,
                orders.countByUserId(userId),
                orders.countByUserIdAndStatus(userId, OrderStatus.PAID));
    }
}
