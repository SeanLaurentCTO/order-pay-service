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
        //  根据 email 查找当前用户
        Optional<User> user = users.findByEmail(AuthService.normalizeEmail(email));
        // Always run BCrypt so response time does not reveal whether the email exists.
        //  通过刚才查找的用户对象查找当前用户对象的 密码 hash  , 进行密码 hash 检查
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(password, hash);
        if (user.isEmpty() || !matches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return tokens.issue(user.get());
    }
}
