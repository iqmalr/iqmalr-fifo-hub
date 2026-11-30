package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;

public interface AuthService {
    AuthResponse login(AuthRequest authRequest);

    LogoutResponse logout(String authorizationHeader);
}
