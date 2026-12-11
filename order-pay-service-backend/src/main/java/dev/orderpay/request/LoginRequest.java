package dev.orderpay.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求格式
 * @param email
 * @param password
 */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {
}
