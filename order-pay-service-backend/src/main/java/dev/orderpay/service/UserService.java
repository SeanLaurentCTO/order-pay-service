package dev.orderpay.service;

import dev.orderpay.response.UserResponse;

/** User queries. */
public interface UserService {

    /** Throws NotFoundException if the user does not exist. */
    UserResponse getById(Long id);
}
