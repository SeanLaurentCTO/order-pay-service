package dev.orderpay.service.impl;

import dev.orderpay.dao.UserRepository;
import dev.orderpay.exception.NotFoundException;
import dev.orderpay.response.UserResponse;
import dev.orderpay.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository users;

    UserServiceImpl(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return users.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}
