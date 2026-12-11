package dev.orderpay.controller;

import dev.orderpay.entity.user.Role;
import dev.orderpay.request.LoginRequest;
import dev.orderpay.request.RegisterRequest;
import dev.orderpay.response.TokenResponse;
import dev.orderpay.response.UserResponse;
import dev.orderpay.service.AuthService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 注册和登录接口。两个地址在 SecurityConfig 中配置为 permitAll，不需要 token。
 * @SecurityRequirements 让 Swagger 不在这两个接口上显示锁图标。
 */
@RestController
@RequestMapping("/api/auth")
@SecurityRequirements
class AuthController {

    private final AuthService auth;

    AuthController(AuthService auth) {
        this.auth = auth;
    }

    /** 注册：角色固定为 USER，调用方无法自己选择。 */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(auth.register(request.email(), request.password(), Role.USER));
    }

    /** 登录：账号密码正确时返回 token，之后的请求放在请求头 Authorization: Bearer <token> 里。 */
    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request.email(), request.password());
    }
}
