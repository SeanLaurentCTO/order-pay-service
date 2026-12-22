package dev.orderpay.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 安全配置：启动时 Spring 调用这里的 @Bean 方法，创建与登录、JWT 相关的对象。
 * 这些对象都是单例，启动时创建一次，之后所有请求共用。
 */
@Configuration
class SecurityConfig {

    /**
     * 定义访问规则，并组装安全过滤器链。
     *
     * <p>这个方法本身不是过滤器，只在启动时执行一次。Spring Security 根据这里的规则
     * 组装一条过滤器链，之后每个请求都会先经过这条链，通过后才进入 Controller。
     *
     * @param http     Spring 提供的构建器，用来声明规则
     * @param resolver Spring MVC 的异常处理入口，用来把安全错误交给 GlobalExceptionHandler
     * @return 组装好的过滤器链
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
        // 安全检查失败时（401 未登录、403 无权限），请求不会进入 Controller。
        // 这里把失败转交给 GlobalExceptionHandler，让错误返回的 JSON 格式和其他接口一致。
        AuthenticationEntryPoint unauthorized =
                (request, response, e) -> resolver.resolveException(request, response, null, e);
        AccessDeniedHandler forbidden =
                (request, response, e) -> resolver.resolveException(request, response, null, e);

        return http
                // 登录凭证放在请求头里，不使用 Cookie，所以不需要 CSRF 防护。
                .csrf(AbstractHttpConfigurer::disable)
                // 无状态：服务器不保存登录状态（不创建 Session），每个请求都靠 token 证明身份。
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 访问规则，从上到下匹配，第一条匹配上的生效。
                // 接口需不需要登录，由这里决定，而不是 Controller 里的注解。
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/products").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // 下单、改单、取消、支付、我的订单只给普通用户：管理员只负责查询，不能购买（返回 403）
                        .requestMatchers("/api/orders/**").hasRole("USER")
                        .requestMatchers(HttpMethod.GET, "/payment-success.html", "/payment-cancel.html").permitAll()  // 付款后的跳转页面，浏览器访问时没有 token
                        .requestMatchers(HttpMethod.POST, "/api/webhooks/stripe").permitAll()  // Stripe 回调：不带 token，靠签名验证身份
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()  // 健康检查：Docker 在容器内调用，不带 token；只返回 UP / DOWN
                        .anyRequest().authenticated())  // 其余接口都要求已登录，例如 /api/users/me
                // 开启 JWT 验证：在过滤器链中加入读取 Bearer token 的过滤器。
                // 它从请求头取出 token，交给下面的 jwtDecoder 验证，再用转换器读取角色。
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .build();
    }

    /**
     * 密码哈希工具（BCrypt）：注册时把密码转成哈希值，登录时用 matches() 比对。
     * 哈希是单向的，无法还原出原密码，所以不是"加密"。
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * token 生成器：登录成功时，由 TokenServiceImpl 用它对 token 签名。
     * 和 jwtDecoder 使用同一个密钥（HS256），所以 JWT_SECRET 不能泄露。
     */
    @Bean
    JwtEncoder jwtEncoder(JwtProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.key()));
    }

    /**
     * token 验证器：每个带 token 的请求都会经过它。它不生成 token，只做检查：
     * 签名是否正确（防篡改）、是否过期、签发者是否为本系统。任何一项不通过都返回 401。
     */
    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.key())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
        return decoder;
    }

    /**
     * 把 token 里的 role 转换成 Spring Security 的权限。
     * 例如 role=ADMIN 会变成 ROLE_ADMIN，上面的 hasRole("ADMIN") 检查的就是它。
     */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
