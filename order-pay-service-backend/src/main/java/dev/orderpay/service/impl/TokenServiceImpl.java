package dev.orderpay.service.impl;

import dev.orderpay.config.JwtProperties;
import dev.orderpay.entity.user.User;
import dev.orderpay.response.TokenResponse;
import dev.orderpay.service.TokenService;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** 签发 token：只在登录成功时调用一次。 */
@Service
public class TokenServiceImpl implements TokenService {

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    TokenServiceImpl(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    @Override
    public TokenResponse issue(User user) {
        Instant now = Instant.now();
        // token 里只放必要且不敏感的信息。token 只签名、不加密，任何人都能读到内容，
        // 所以不能放密码；邮箱等信息需要时再用用户 id 去数据库查。
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())                // iss：签发者
                .subject(user.getId().toString())           // sub：用户 id
                .issuedAt(now)                              // iat：签发时间
                .expiresAt(now.plus(properties.ttl()))      // exp：过期时间
                .claim("role", user.getRole().name())       // role：USER 或 ADMIN
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        // 用密钥签名，生成 "头部.内容.签名" 三段式字符串。内容被改动后签名就对不上了。
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", properties.ttl().toSeconds());
    }
}
