
package com.inetz.googlesheetleadsync.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.UserRepository;

@Configuration
public class InitialAdminConfig {

    @Bean
    @ConditionalOnProperty(
        name = "app.initial-admin.enabled",
        havingValue = "true"
    )
    public ApplicationRunner createSuperAdmin(
            UserRepository users,
            PasswordEncoder encoder,
            @Value("${app.initial-admin.email}") String email,
            @Value("${app.initial-admin.password}") String password) {

        return args -> {

            if (users.count() != 0) {
                return;
            }

            if (email == null || email.isBlank() ||
                password == null || password.length() < 12) {

                throw new IllegalStateException(
                    "Initial admin email and secure password required"
                );
            }

            String normalizedEmail = email.trim()
                .toLowerCase(Locale.ROOT);

            if (!normalizedEmail.matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalStateException(
                    "Invalid initial admin email"
                );
            }

            User admin = User.builder()
                .name("amalraj")
                .email(normalizedEmail)
                .password(encoder.encode(password))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

            users.saveAndFlush(admin);
        };
    }
}
