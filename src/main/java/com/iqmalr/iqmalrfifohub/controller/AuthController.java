package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;
import com.iqmalr.iqmalrfifohub.model.response.RegisterResponse;
import com.iqmalr.iqmalrfifohub.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.AUTH)
public class AuthController {
    private final AuthService authService;

    @PostMapping(ApiBash.REGISTER)
    public ResponseEntity<CommonResponse<?>> registerAdmin(@RequestBody AuthRequest authRequest){
        RegisterResponse registerResponse = authService.createAdmin(authRequest);
        CommonResponse<RegisterResponse> response = CommonResponse.<RegisterResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message(ApiBash.SUCCESS_REGISTER)
                .data(registerResponse)
                .build();
        return ResponseEntity.ok(response);
    }
    @PostMapping(ApiBash.REGISTER_USER)
    public ResponseEntity<CommonResponse<?>> registerUser(@RequestBody AuthRequest authRequest){
        RegisterResponse registerResponse = authService.createUser(authRequest);
        CommonResponse<RegisterResponse> response = CommonResponse.<RegisterResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message(ApiBash.SUCCESS_REGISTER)
                .data(registerResponse)
                .build();
        return ResponseEntity.ok(response);
    }
    @PostMapping(ApiBash.LOGIN)
    public ResponseEntity<CommonResponse<AuthResponse>> loginAdmin(@RequestBody AuthRequest authRequest){
        AuthResponse authResponse = authService.login(authRequest);
        CommonResponse<AuthResponse> response = CommonResponse.<AuthResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message(ApiBash.SUCCESS_LOGIN)
                .data(authResponse)
                .build();
        return ResponseEntity.ok(response);
    }
    @PostMapping(ApiBash.LOGOUT)
    public ResponseEntity<CommonResponse<LogoutResponse>> logout(HttpServletRequest httpServletRequest) {
        LogoutResponse logoutResponse = authService.logout(httpServletRequest);

        CommonResponse<LogoutResponse> response = CommonResponse.<LogoutResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message(ApiBash.SUCCESS_LOGOUT)
                .data(logoutResponse)
                .build();
        return ResponseEntity.ok(response);
    }
}
