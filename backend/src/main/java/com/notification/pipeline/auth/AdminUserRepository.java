package com.notification.pipeline.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminUserRepository extends JpaRepository<AdminUser, Long> {

    @EntityGraph(attributePaths = "allowedTenants")
    Optional<AdminUser> findByUsername(String username);
}
