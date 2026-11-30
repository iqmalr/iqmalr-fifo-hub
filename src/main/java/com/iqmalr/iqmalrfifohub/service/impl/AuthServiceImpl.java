package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;
import com.iqmalr.iqmalrfifohub.security.JwtTokenProvider;
import com.iqmalr.iqmalrfifohub.service.AuthService;
import com.iqmalr.iqmalrfifohub.service.TokenBlacklistService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final AuthenticationManager authenticationManager;

    @Override
    public AuthResponse login(AuthRequest authRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(authRequest.getUsername(), authRequest.getPassword())
        );
        UserAccount user = (UserAccount) authentication.getPrincipal();
        String role = user.getRole().name();
        return AuthResponse.builder()
                .accessToken(jwtTokenProvider.generateToken(user.getUsername(), role))
                .role(role)
                .build();
    }

    @Override
    public LogoutResponse logout(String authorizationHeader) {
        String token = jwtTokenProvider.resolveToken(authorizationHeader);
        if (token == null || !jwtTokenProvider.validateToken(token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, Constant.TOKEN_INVALID);
        }
        long expirationTime = jwtTokenProvider.getExpirationTime(token);
        tokenBlacklistService.blackListToken(token, expirationTime);
        return LogoutResponse.builder()
                .message(Constant.LOGOUT_SUCCESS_MESSAGE)
                .expiredIn(expirationTime)
                .build();
    }
}
