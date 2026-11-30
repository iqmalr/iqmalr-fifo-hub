package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;
import com.iqmalr.iqmalrfifohub.model.response.RegisterResponse;
import jakarta.servlet.http.HttpServletRequest;

public interface AuthService {
    RegisterResponse createAdmin(AuthRequest authRequest);

    RegisterResponse createUser(AuthRequest authRequest);

    AuthResponse login(AuthRequest authRequest);

    LogoutResponse logout(HttpServletRequest httpServletRequest);
}
