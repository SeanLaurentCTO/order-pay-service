package dev.orderpay.service;

import dev.orderpay.entity.user.User;
import dev.orderpay.response.TokenResponse;

/** Issues signed JWT access tokens. */
public interface TokenService {

    TokenResponse issue(User user);
}
