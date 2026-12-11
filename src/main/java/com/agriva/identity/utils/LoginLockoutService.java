package com.agriva.identity.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoginLockoutService {

    private final StringRedisTemplate redis;

    @Value("${agriva.rate-limit.login-per-hour-per-user:10}")
    private int maxFailedLoginAttempts;

    public boolean isLocked(String identity) {
        try {
            String v = redis.opsForValue().get(IdentityConstants.LOGIN_FAIL_KEY_PREFIX + identity);
            return v != null && Integer.parseInt(v) >= maxFailedLoginAttempts;
        } catch (Exception e) {
            log.warn("Login lockout lookup failed (fail-open): {}", e.getMessage());
            return false;
        }
    }

    public void recordFailure(String identity) {
        try {
            String key = IdentityConstants.LOGIN_FAIL_KEY_PREFIX + identity;
            Long n = redis.opsForValue().increment(key);
            if (n != null && n == 1L) {
                redis.expire(key, Duration.ofMinutes(IdentityConstants.LOCKOUT_MINUTES));
            }
        } catch (Exception e) {
            log.warn("Login lockout write failed: {}", e.getMessage());
        }
    }

    public void clear(String identity) {
        try {
            redis.delete(IdentityConstants.LOGIN_FAIL_KEY_PREFIX + identity);
        } catch (Exception ignored) {
        }
    }

    public long getLockoutSeconds() {
        return Duration.ofMinutes(IdentityConstants.LOCKOUT_MINUTES).getSeconds();
    }
}