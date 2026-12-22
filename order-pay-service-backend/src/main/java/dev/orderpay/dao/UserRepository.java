package dev.orderpay.dao;

import dev.orderpay.entity.user.User;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    /** 管理员按邮箱片段查用户：WHERE email LIKE %?%（排序和分页由 Pageable 决定） */
    Page<User> findByEmailContaining(String email, Pageable pageable);
}
