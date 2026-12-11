package dev.orderpay.controller;

import dev.orderpay.response.UserResponse;
import dev.orderpay.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
class UserController {

    private final UserService userService;

    UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 查看当前登录用户。
     *
     * <p>能执行到这里，说明 token 已经在过滤器链中验证通过。是否需要登录由 SecurityConfig
     * 的规则决定（anyRequest().authenticated()），@AuthenticationPrincipal 本身不做检查，
     * 只是把验证通过的 token 作为参数传进来。
     *
     * <p>用户 id 来自 token 的 sub 字段，而不是请求参数，所以只能查到自己。
     */
    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return userService.getById(Long.valueOf(jwt.getSubject()));
    }
}
