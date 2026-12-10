package dev.orderpay.auth;

import dev.orderpay.common.BadRequestException;
import dev.orderpay.common.ConflictException;
import dev.orderpay.user.Role;
import dev.orderpay.user.User;
import dev.orderpay.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final String dummyHash;

    AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("no-such-user");
    }

    User register(String email, String password, Role role) {
        // BCrypt only uses the first 72 bytes; non-ASCII characters take more than one.
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("Password must be at most " + BCRYPT_MAX_BYTES + " bytes");
        }
        User user = new User(
                normalizeEmail(email),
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

    TokenResponse login(String email, String password) {
        Optional<User> user = users.findByEmail(normalizeEmail(email));
        // Always run BCrypt so response time does not reveal whether the email exists.
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(password, hash);
        if (user.isEmpty() || !matches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return tokens.issue(user.get());
    }

    static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
