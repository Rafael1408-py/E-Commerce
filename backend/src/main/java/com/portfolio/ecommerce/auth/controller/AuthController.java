package com.portfolio.ecommerce.auth.controller;

import com.portfolio.ecommerce.auth.dto.AuthResponse;
import com.portfolio.ecommerce.auth.dto.LoginRequest;
import com.portfolio.ecommerce.auth.dto.RegisterRequest;
import com.portfolio.ecommerce.auth.dto.RefreshRequest;
import com.portfolio.ecommerce.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Controller de autenticação: valida a entrada e delega ao AuthService. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String authorization,
                                       @RequestHeader(value = "X-Refresh-Token", required = false) String refreshToken) {
        String accessToken = authorization.substring("Bearer ".length());
        authService.logout(accessToken, refreshToken);
        return ResponseEntity.noContent().build();
    }
}
