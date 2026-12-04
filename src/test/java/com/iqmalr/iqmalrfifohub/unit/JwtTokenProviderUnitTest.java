package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderUnitTest {
    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "secretKey", "0123456789-0123456789-0123456789-xx");
        ReflectionTestUtils.setField(provider, "expirationTime", 60_000L);
    }

    @Test
    void generateThenReadBack() {
        String token = provider.generateToken("alice", "ROLE_STAFF");
        assertTrue(provider.validateToken(token));
        assertEquals("alice", provider.getUserNameFromToken(token));
        assertEquals("ROLE_STAFF", provider.getRoleFromToken(token));
        long left = provider.getExpirationTime(token);
        assertTrue(left > 0 && left <= 60_000);
    }

    @Test
    void sameSecondTokensAreDifferent() {
        assertNotEquals(provider.generateToken("a", "R"), provider.generateToken("a", "R"));
    }

    @Test
    void expiredAndGarbageTokensAreInvalid() {
        ReflectionTestUtils.setField(provider, "expirationTime", -1000L);
        assertFalse(provider.validateToken(provider.generateToken("a", "R")));
        assertFalse(provider.validateToken("not-a-jwt"));
    }

    @Test
    void tokenSignedWithOtherSecretIsInvalid() {
        String token = provider.generateToken("a", "R");
        ReflectionTestUtils.setField(provider, "secretKey", "another-secret-another-secret-another!!");
        assertFalse(provider.validateToken(token));
    }

    @Test
    void resolveToken() {
        assertEquals("abc", provider.resolveToken("Bearer abc"));
        assertNull(provider.resolveToken("Basic abc"));
        assertNull(provider.resolveToken(null));
    }

    @Test
    void shortSecretFailsStartup() {
        ReflectionTestUtils.setField(provider, "secretKey", "short");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> ReflectionTestUtils.invokeMethod(provider, "validateSecret"));
        assertTrue(e.getMessage().contains("JWT_SECRET"));
        ReflectionTestUtils.setField(provider, "secretKey", "0123456789-0123456789-0123456789-xx");
        assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(provider, "validateSecret"));
    }
}
