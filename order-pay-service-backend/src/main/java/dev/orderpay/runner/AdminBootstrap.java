package dev.orderpay.runner;

import dev.orderpay.dao.UserRepository;
import dev.orderpay.entity.user.Role;
import dev.orderpay.entity.user.User;
import dev.orderpay.service.AuthService;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the first administrator from configuration; the public API only creates USER accounts. */
@Component
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AuthService auth;
    private final UserRepository users;
    private final String email;
    private final String password;

    AdminBootstrap(AuthService auth, UserRepository users,
            @Value("${app.admin.email}") String email,
            @Value("${app.admin.password}") String password) {
        this.auth = auth;
        this.users = users;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        Optional<User> existing = users.findByEmail(AuthService.normalizeEmail(email));
        if (existing.isEmpty()) {
            auth.register(email, password, Role.ADMIN);
            log.info("Administrator account created");
        } else if (existing.get().getRole() != Role.ADMIN) {
            // Never promote: someone else may have registered this address.
            log.warn("ADMIN_EMAIL belongs to a regular user; no administrator was created");
        }
    }
}
