package com.anthony.engsoft.estimator.config;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.anthony.engsoft.estimator.user.AppUser;
import com.anthony.engsoft.estimator.user.AppUserRepository;
import com.anthony.engsoft.estimator.user.UserRole;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

@Configuration
public class BootstrapAdminConfiguration {

    @Bean
    ApplicationRunner bootstrapAdmin(
        AppUserRepository userRepository,
        PasswordEncoder passwordEncoder,
        org.springframework.core.env.Environment environment
    ) {
        return args -> {
            String username = environment.getProperty("app.bootstrap-admin.username", "").trim()
                .toLowerCase(Locale.ROOT);
            String password = environment.getProperty("app.bootstrap-admin.password", "");

            if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
                throw new IllegalStateException(
                    "Set ADMIN_USERNAME and ADMIN_PASSWORD to provision the initial administrator."
                );
            }
            if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException(
                    "ADMIN_PASSWORD must be at least 12 characters and no more than 72 UTF-8 bytes."
                );
            }

            AppUser admin = userRepository.findByUsernameIgnoreCase(username).orElse(null);
            if (admin == null) {
                userRepository.saveAndFlush(
                    new AppUser(username, passwordEncoder.encode(password), UserRole.ADMIN)
                );
            } else {
                boolean changed = false;
                if (admin.getRole() != UserRole.ADMIN) {
                    admin.setRole(UserRole.ADMIN);
                    changed = true;
                }
                if (!passwordEncoder.matches(password, admin.getPasswordHash())) {
                    admin.setPasswordHash(passwordEncoder.encode(password));
                    changed = true;
                }
                if (changed) {
                    userRepository.saveAndFlush(admin);
                }
            }
        };
    }
}
