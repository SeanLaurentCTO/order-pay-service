package dev.orderpay.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录接口的请求体，对应前端提交的 JSON：{"email": "...", "password": "..."}。
 * Controller 方法参数上的 @Valid 会触发这里的校验，不通过直接返回 400。
 *
 * @param email    邮箱，不能为空
 * @param password 明文密码，不能为空；只用于比对，不会保存
 */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {
}
