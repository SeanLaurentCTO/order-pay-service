package dev.orderpay.response;

import dev.orderpay.entity.user.Role;
import dev.orderpay.entity.user.User;
import java.time.Instant;

public record UserResponse(Long id, String email, Role role, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
