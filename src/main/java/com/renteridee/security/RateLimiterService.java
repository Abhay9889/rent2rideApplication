package com.renteridee.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);

    private final StringRedisTemplate redisTemplate;

    public RateLimiterService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Fixed-window rate limiter backed by Redis. When Redis is unreachable the
     * request is ALLOWED (fail-open) so login/OTP never break for real users —
     * the limiter is abuse protection, not a business rule.
     */
    public boolean isAllowed(String key, int maxRequests, int windowSeconds) {
        String redisKey = "ratelimit:" + key;
        try {
            Long current = redisTemplate.opsForValue().increment(redisKey);

            if (current != null && current == 1) {
                redisTemplate.expire(redisKey, Duration.ofSeconds(windowSeconds));
            }

            return current == null || current <= maxRequests;
        } catch (Exception e) {
            log.warn("Rate limiter unavailable ({}), allowing request for key {}", e.getMessage(), key);
            return true;
        }
    }
}
