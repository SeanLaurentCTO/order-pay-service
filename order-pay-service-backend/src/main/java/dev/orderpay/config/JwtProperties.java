package dev.orderpay.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置，启动时最先加载。
 *
 * <p>启动类上的 @ConfigurationPropertiesScan 会找到它，把 application.yml 里 app.jwt.* 的值
 * 填进来，其中 secret 来自 .env 的 JWT_SECRET。
 *
 * @param secret 签名密钥，至少 32 字节
 * @param issuer 签发者名称，写进 token，验证时也会检查
 * @param ttl    token 有效期，当前为 30 分钟
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, String issuer, Duration ttl) {

    private static final int MIN_SECRET_BYTES = 32;

    // 在构造方法里检查密钥长度：密钥缺失或太短时直接启动失败，而不是等到登录时才出错。
    // 不用 @Size 注解，是因为它的启动错误信息会把密钥打印到日志里。
    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "JWT_SECRET must be set to at least " + MIN_SECRET_BYTES + " bytes");
        }
    }

    /** 把密钥字符串转换成 HS256 算法使用的密钥对象，供 jwtEncoder 和 jwtDecoder 共用。 */
    SecretKey key() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** 打印配置时隐藏密钥，防止它出现在日志里。 */
    @Override
    public String toString() {
        return "JwtProperties[secret=***, issuer=" + issuer + ", ttl=" + ttl + "]";
    }
}
