package com.renteridee.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RateLimiterServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private RateLimiterService rateLimiterService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("isAllowed: First request sets TTL and returns true")
    void isAllowed_FirstRequest_SetsTtlAndReturnsTrue() {
        when(valueOperations.increment("ratelimit:ip:127.0.0.1")).thenReturn(1L);

        boolean allowed = rateLimiterService.isAllowed("ip:127.0.0.1", 3, 600);

        assertTrue(allowed);
        verify(redisTemplate).expire(eq("ratelimit:ip:127.0.0.1"), eq(Duration.ofSeconds(600)));
    }

    @Test
    @DisplayName("isAllowed: Request within limit returns true")
    void isAllowed_WithinLimit_ReturnsTrue() {
        when(valueOperations.increment("ratelimit:phone:9876543210")).thenReturn(3L);

        boolean allowed = rateLimiterService.isAllowed("phone:9876543210", 3, 600);

        assertTrue(allowed);
        verify(redisTemplate, never()).expire(any(), any());
    }

    @Test
    @DisplayName("isAllowed: Request exceeding limit returns false")
    void isAllowed_ExceedsLimit_ReturnsFalse() {
        when(valueOperations.increment("ratelimit:phone:9876543210")).thenReturn(4L);

        boolean allowed = rateLimiterService.isAllowed("phone:9876543210", 3, 600);

        assertFalse(allowed);
    }
}
