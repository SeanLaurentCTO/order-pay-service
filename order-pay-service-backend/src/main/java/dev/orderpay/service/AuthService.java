package dev.orderpay.service;

import dev.orderpay.entity.user.Role;
import dev.orderpay.entity.user.User;
import dev.orderpay.response.TokenResponse;
import java.util.Locale;

/** Registration and login. */
public interface AuthService {

    /** Creates a user with an encrypted password; throws ConflictException if the email is taken. */
    User register(String email, String password, Role role);

    /** Checks the password and issues an access token; throws BadCredentialsException on failure. */
    TokenResponse login(String email, String password);

    /** Emails are stored trimmed and in lower case so the same address cannot register twice. */
    static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
