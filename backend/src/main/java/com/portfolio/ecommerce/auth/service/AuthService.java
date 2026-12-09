package com.portfolio.ecommerce.auth.service;

import com.portfolio.ecommerce.auth.dto.AuthResponse;
import com.portfolio.ecommerce.auth.dto.LoginRequest;
import com.portfolio.ecommerce.auth.dto.RegisterRequest;
import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.security.JwtService;
import com.portfolio.ecommerce.security.TokenRevocationService;
import com.portfolio.ecommerce.user.dto.UserResponse;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import com.portfolio.ecommerce.user.mapper.UserMapper;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Regras de autenticação: cadastro, login, refresh e revogação (logout). */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;

    public AuthService(UserRepository userRepository,
                       UserMapper userMapper,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       TokenRevocationService tokenRevocationService) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenRevocationService = tokenRevocationService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("E-mail já cadastrado");
        }

        User user = new User(
                null,
                request.name(),
                request.email(),
                passwordEncoder.encode(request.password()),
                UserRole.CUSTOMER,
                true,
                Instant.now(),
                Instant.now());
        user = userRepository.save(user);

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResourceNotFoundException("E-mail ou senha inválidos"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResourceNotFoundException("E-mail ou senha inválidos");
        }

        if (!user.isEnabled()) {
            throw new ConflictException("Usuário desativado");
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        String userId = tokenRevocationService.getRefreshToken(refreshToken)
                .orElseThrow(() -> new ResourceNotFoundException("Refresh token inválido ou expirado"));

        // rotação: invalida o refresh token atual e emite um novo
        tokenRevocationService.deleteRefreshToken(refreshToken);

        User user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        return buildAuthResponse(user);
    }

    @Transactional
    public void logout(String accessToken, String refreshToken) {
        // revoga o access token pelo tempo que lhe resta
        long remainingMs = jwtService.extractExpiration(accessToken).getTime() - System.currentTimeMillis();
        if (remainingMs > 0) {
            tokenRevocationService.revokeAccessToken(jwtService.extractJti(accessToken), remainingMs / 1000);
        }
        // remove o refresh token
        tokenRevocationService.deleteRefreshToken(refreshToken);
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken();
        tokenRevocationService.saveRefreshToken(
                refreshToken,
                user.getId().toString(),
                jwtService.refreshTokenTtlSeconds());

        UserResponse userResponse = userMapper.toResponse(user);

        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtService.accessTokenExpirationSeconds(),
                userResponse);
    }
}
