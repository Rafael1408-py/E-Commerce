package com.portfolio.ecommerce.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Revogação de tokens: refresh tokens armazenados como hash e access tokens na denylist (logout). */
@Service
public class TokenRevocationService {

    private static final String REFRESH_PREFIX = "auth:refresh:";
    private static final String REVOKED_PREFIX = "auth:revoked:";

    private final StringRedisTemplate redis;

    public TokenRevocationService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void saveRefreshToken(String hash, String userId, long ttlSeconds) {
        redis.opsForValue().set(REFRESH_PREFIX + hash, userId, ttlSeconds, TimeUnit.SECONDS);
    }

    public Optional<String> getRefreshToken(String hash) {
        String value = redis.opsForValue().get(REFRESH_PREFIX + hash);
        return Optional.ofNullable(value);
    }

    public void deleteRefreshToken(String hash) {
        redis.delete(REFRESH_PREFIX + hash);
    }

    public void revokeAccessToken(String jti, long ttlSeconds) {
        redis.opsForValue().set(REVOKED_PREFIX + jti, "1", ttlSeconds, TimeUnit.SECONDS);
    }

    public boolean isAccessTokenRevoked(String jti) {
        return Boolean.TRUE.equals(redis.hasKey(REVOKED_PREFIX + jti));
    }
}
