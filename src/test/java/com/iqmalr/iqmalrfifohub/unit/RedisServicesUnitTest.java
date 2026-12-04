package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.service.LoginRateLimiter;
import com.iqmalr.iqmalrfifohub.service.impl.TokenBlacklistServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class RedisServicesUnitTest {
    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;

    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
    }

    @Test
    void blacklistStoresSha256NotRawToken() {
        TokenBlacklistServiceImpl service = new TokenBlacklistServiceImpl(redis);
        service.blackListToken("secret.jwt.token", 5000);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(ops).set(key.capture(), eq("blacklisted"), eq(5000L), eq(TimeUnit.MILLISECONDS));
        assertNotEquals("secret.jwt.token", key.getValue());
        assertEquals(64, key.getValue().length());
    }

    @Test
    void blacklistLookup() {
        TokenBlacklistServiceImpl service = new TokenBlacklistServiceImpl(redis);
        when(redis.hasKey(anyString())).thenReturn(true, false, null);
        assertTrue(service.isTokenBlacklisted("t"));
        assertFalse(service.isTokenBlacklisted("t"));
        assertFalse(service.isTokenBlacklisted("t"));
    }

    @Test
    void rateLimiterBlocksAtFiveFailures() {
        LoginRateLimiter limiter = new LoginRateLimiter(redis);
        when(ops.get("login:fail:1.1.1.1")).thenReturn(null, "4", "5");
        assertDoesNotThrow(() -> limiter.checkAllowed("1.1.1.1"));
        assertDoesNotThrow(() -> limiter.checkAllowed("1.1.1.1"));
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> limiter.checkAllowed("1.1.1.1"));
        assertEquals(429, e.getStatusCode().value());
    }

    @Test
    void firstFailureStartsTheWindowLaterOnesDoNot() {
        LoginRateLimiter limiter = new LoginRateLimiter(redis);
        when(ops.increment("login:fail:ip")).thenReturn(1L, 2L, null);
        limiter.recordFailure("ip");
        verify(redis).expire("login:fail:ip", Duration.ofSeconds(60));
        limiter.recordFailure("ip");
        limiter.recordFailure("ip");
        verify(redis, times(1)).expire(anyString(), any(Duration.class));
    }
}
