package com.iqmalr.iqmalrfifohub.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.iqmalr.iqmalrfifohub.constant.Constant;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class JwtTokenProvider {
    @Value("${iqmalrfifohub.secret-key}")
    private String secretKey;
    @Value("${iqmalrfifohub.expiration}")
    private long expirationTime;

    @PostConstruct
    void validateSecret() {
        if (secretKey == null || secretKey.length() < 32) {
            throw new IllegalStateException(Constant.SECRET_TOO_SHORT);
        }
    }

    public String resolveToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(Constant.BEARER_PREFIX)) {
            return null;
        }
        return authorizationHeader.substring(Constant.BEARER_PREFIX.length());
    }

    public String getUserNameFromToken(String token) {
        return getDecodedJWT(token).getSubject();
    }

    public boolean validateToken(String token) {
        try {
            return !getDecodedJWT(token).getExpiresAt().before(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    public String getRoleFromToken(String token) {
        return getDecodedJWT(token).getClaim(Constant.ROLE_CLAIM).asString();
    }

    public String generateToken(String username, String role) {
        return JWT.create()
                .withSubject(username)
                // unique id: two logins in the same second must not yield the same (blacklistable) token
                .withJWTId(java.util.UUID.randomUUID().toString())
                .withClaim(Constant.ROLE_CLAIM, role)
                .withExpiresAt(new Date(System.currentTimeMillis() + expirationTime))
                .sign(Algorithm.HMAC512(secretKey));
    }

    public long getExpirationTime(String token) {
        return getDecodedJWT(token).getExpiresAt().getTime() - System.currentTimeMillis();
    }

    private DecodedJWT getDecodedJWT(String token) {
        return JWT.require(Algorithm.HMAC512(secretKey))
                .build()
                .verify(token);
    }
}
