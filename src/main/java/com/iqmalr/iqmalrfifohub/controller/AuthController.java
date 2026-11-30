package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;
import com.iqmalr.iqmalrfifohub.service.AuthService;
import com.iqmalr.iqmalrfifohub.service.LoginRateLimiter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.AUTH)
public class AuthController {
    private final AuthService authService;
    private final LoginRateLimiter loginRateLimiter;

    @PostMapping(ApiBash.LOGIN)
    public ResponseEntity<CommonResponse<AuthResponse>> login(@Valid @RequestBody AuthRequest authRequest, HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        loginRateLimiter.checkAllowed(ip);
        try {
            return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_LOGIN, authService.login(authRequest));
        } catch (BadCredentialsException e) {
            loginRateLimiter.recordFailure(ip);
            throw e;
        }
    }

    @PostMapping(ApiBash.LOGOUT)
    public ResponseEntity<CommonResponse<LogoutResponse>> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_LOGOUT, authService.logout(authorizationHeader));
    }
}
