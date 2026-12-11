package dev.orderpay.service.impl;

import dev.orderpay.dao.UserRepository;
import dev.orderpay.entity.user.Role;
import dev.orderpay.entity.user.User;
import dev.orderpay.exception.BadRequestException;
import dev.orderpay.exception.ConflictException;
import dev.orderpay.response.TokenResponse;
import dev.orderpay.service.AuthService;
import dev.orderpay.service.TokenService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl implements AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final String dummyHash;

    AuthServiceImpl(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("no-such-user");
    }

    @Override
    public User register(String email, String password, Role role) {
        // BCrypt only uses the first 72 bytes; non-ASCII characters take more than one.
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("Password must be at most " + BCRYPT_MAX_BYTES + " bytes");
        }
        User user = new User(
                AuthService.normalizeEmail(email),
                passwordEncoder.encode(password),
                role,
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // The unique key decides, so two simultaneous registrations cannot both succeed.
            throw new ConflictException("Email is already registered");
        }
    }

    @Override
    public TokenResponse login(String email, String password) {
        // 1. 按邮箱查找用户（邮箱先统一成小写），可能查不到
        Optional<User> user = users.findByEmail(AuthService.normalizeEmail(email));
        // 2. 取出该用户保存的密码哈希；用户不存在时，改用一个假的哈希值 dummyHash
        // 3. 用 BCrypt 比对输入的密码和哈希值
        // 用户不存在时也照样比对一次，让响应时间相同，别人就无法借此判断邮箱是否注册过。
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(password, hash);
        // 4. 用户不存在和密码错误返回同一个错误（401），同样是为了不暴露邮箱是否注册过
        if (user.isEmpty() || !matches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        // 5. 验证通过，签发 token
        return tokens.issue(user.get());
    }
}
