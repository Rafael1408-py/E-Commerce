package com.portfolio.ecommerce.security;

import com.portfolio.ecommerce.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.function.Function;

/** Emissão e leitura de claims de JWTs de acesso (HS256, segredo por variável de ambiente). */
@Service
public class JwtService {

    private final SecretKey secretKey;
    private final long accessTokenExpirationMs;
    private final long refreshTokenTtlSeconds;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-token-expiration-ms:900000}") long accessTokenExpirationMs,
                      @Value("${app.jwt.refresh-token-ttl-seconds:604800}") long refreshTokenTtlSeconds) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpirationMs = accessTokenExpirationMs;
        this.refreshTokenTtlSeconds = refreshTokenTtlSeconds;
    }

    /** Gera o JWT de acesso (15 min por padrão) contendo sub=id do usuário, role e jti. */
    public String generateAccessToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessTokenExpirationMs);
        String jti = UUID.randomUUID().toString();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .claim("jti", jti)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    /** Gera um refresh token opaco (UUID aleatório) a ser armazenado no Redis. */
    public String generateRefreshToken() {
        return UUID.randomUUID().toString();
    }

    /** Tempo de vida do access token em segundos (para expor ao cliente). */
    public long accessTokenExpirationSeconds() {
        return accessTokenExpirationMs / 1000;
    }

    /** Tempo de vida do refresh token em segundos (TTL no Redis). */
    public long refreshTokenTtlSeconds() {
        return refreshTokenTtlSeconds;
    }

    public String extractJti(String token) {
        return extractClaim(token, claims -> claims.get("jti", String.class));
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
