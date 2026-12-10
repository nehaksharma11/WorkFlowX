package com.workflowx.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

@Configuration
public class BootstrapAdmin {
    @Bean
    ApplicationRunner adminBootstrapRunner(UserAccountRepository users,
                                           RoleRepository roles,
                                           PasswordEncoder passwordEncoder,
                                           @Value("${app.bootstrap-admin.email:}") String email,
                                           @Value("${app.bootstrap-admin.password:}") String password) {
        return args -> {
            if (email.isBlank() && password.isBlank()) {
                return;
            }
            if (email.isBlank() || password.isBlank()) {
                throw new IllegalStateException(
                        "Both BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD must be set");
            }
            String normalizedEmail = email.trim().toLowerCase();
            if (users.existsByEmailIgnoreCase(normalizedEmail)) {
                return;
            }
            if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException(
                        "BOOTSTRAP_ADMIN_PASSWORD must be at least 12 characters and no more than 72 UTF-8 bytes");
            }
            Role adminRole = roles.findByName(RoleName.ADMIN)
                    .orElseThrow(() -> new IllegalStateException("ADMIN role is not configured"));
            users.save(new UserAccount(normalizedEmail, passwordEncoder.encode(password), adminRole));
        };
    }
}
