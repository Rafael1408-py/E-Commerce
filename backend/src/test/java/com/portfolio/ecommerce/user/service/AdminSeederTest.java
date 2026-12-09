package com.portfolio.ecommerce.user.service;

import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Testes do seed do administrador a partir das variáveis de ambiente. */
class AdminSeederTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    @Test
    void createsAdminWhenConfiguredAndEmailIsFree() {
        when(userRepository.existsByEmail("admin@test.local")).thenReturn(false);
        when(passwordEncoder.encode("segredo")).thenReturn("hash-bcrypt");

        new AdminSeeder(userRepository, passwordEncoder, "admin@test.local", "segredo").run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("admin@test.local", saved.getEmail());
        assertEquals(UserRole.ADMIN, saved.getRole());
        assertEquals("hash-bcrypt", saved.getPasswordHash());
        assertTrue(saved.isEnabled());
    }

    @Test
    void doesNothingWhenCredentialsAreMissing() {
        new AdminSeeder(userRepository, passwordEncoder, "", "").run(null);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        when(userRepository.existsByEmail("admin@test.local")).thenReturn(true);

        new AdminSeeder(userRepository, passwordEncoder, "admin@test.local", "segredo").run(null);

        verify(userRepository, never()).save(any());
    }
}
