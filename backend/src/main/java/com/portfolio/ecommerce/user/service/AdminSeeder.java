package com.portfolio.ecommerce.user.service;

import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Cria o primeiro usuário ADMIN a partir das variáveis de ambiente (app.admin.email/password),
 * caso ainda não exista. Sem as variáveis definidas, não faz nada.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminSeeder(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${app.admin.email:}") String adminEmail,
                       @Value("${app.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            return;
        }
        if (userRepository.existsByEmail(adminEmail)) {
            return;
        }
        User admin = new User(
                null,
                "Administrador",
                adminEmail,
                passwordEncoder.encode(adminPassword),
                UserRole.ADMIN,
                true,
                Instant.now(),
                Instant.now());
        userRepository.save(admin);
        log.info("Usuário administrador criado para {}", adminEmail);
    }
}
