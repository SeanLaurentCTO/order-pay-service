package dev.orderpay.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 注册接口的请求体，对应前端提交的 JSON。
 * Controller 方法参数上的 @Valid 会触发这里的校验，不通过直接返回 400 并列出出错的字段。
 *
 * <p>这里没有 role 字段，所以调用方无法把自己注册成管理员。
 *
 * @param email    邮箱，必须是合法格式，最长 254 个字符
 * @param password 明文密码，8 到 72 个字符；保存前会被转成哈希值
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String password) {
}
