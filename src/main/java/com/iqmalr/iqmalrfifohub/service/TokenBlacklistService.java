package com.iqmalr.iqmalrfifohub.service;

public interface TokenBlacklistService {
    void blackListToken(String token, long expirationTimeMillis);

    boolean isTokenBlacklisted(String token);
}
