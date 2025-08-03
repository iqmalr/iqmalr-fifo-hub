package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;
import com.iqmalr.iqmalrfifohub.model.response.RegisterResponse;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import com.iqmalr.iqmalrfifohub.security.JwtAuthenticationFilter;
import com.iqmalr.iqmalrfifohub.security.JwtTokenProvider;
import com.iqmalr.iqmalrfifohub.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    public final PasswordEncoder passwordEncoder;
    private final UserAccountRepository userAccountRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final RedisTokenBlacklistService redisTokenBlacklistService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final AuthenticationManager authenticationManager;

    @Override
    public RegisterResponse createAdmin(AuthRequest authRequest){
        try {
            UserRole userRole = UserRole.ROLE_ADMIN;
            UserAccount userAccount=UserAccount.builder()
                    .username(authRequest.getUsername())
                    .password(passwordEncoder.encode(authRequest.getPassword()))
                    .role(userRole)
                    .build();
            userAccountRepository.saveAndFlush(userAccount);
            return toRegisterResponse(userAccount);
        } catch (Exception e){
            throw new ResponseStatusException(HttpStatus.CONFLICT, Constant.USERNAME_DUPLICATE);
        }
    }
    @Override
    public RegisterResponse createUser(AuthRequest authRequest){
        try {
            UserRole userRole = UserRole.ROLE_USER;
            UserAccount userAccount=UserAccount.builder()
                    .username(authRequest.getUsername())
                    .password(passwordEncoder.encode(authRequest.getPassword()))
                    .role(userRole)
                    .build();
            userAccountRepository.saveAndFlush(userAccount);
            return toRegisterResponse(userAccount);
        } catch (Exception e){
            throw new ResponseStatusException(HttpStatus.CONFLICT, Constant.USERNAME_DUPLICATE);
        }
    }
    @Override
    public AuthResponse login(AuthRequest authRequest){
        Authentication authentication=authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(authRequest.getUsername(), authRequest.getPassword())
        );
        User user=(User) authentication.getPrincipal();
        String token = jwtTokenProvider.generateToken(user.getUsername(), user.getAuthorities().toString());
        return AuthResponse.builder()
                .accessToken(token)
                .role(user.getAuthorities().toString())
                .build();
//        String role = user.getAuthorities()
//                .stream()
//                .findFirst()
//                .map(Object::toString)
//                .orElse("ROLE_USER");
//
//        return AuthResponse.builder()
//                .accessToken(token)
//                .role(role)
//                .build();

    }
    private static RegisterResponse toRegisterResponse(UserAccount userAccount){
        return RegisterResponse.builder()
                .id(userAccount.getId())
                .username(userAccount.getUsername())
                .role(userAccount.getRole().getDescription())
                .build();
    }
    @Override
    public LogoutResponse logout(HttpServletRequest httpServletRequest){
        String token=jwtAuthenticationFilter.extractTokenFromRequest(httpServletRequest);
        if (token==null||!jwtTokenProvider.validateToken(token)){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token");
        }
        Long expirationTime= jwtTokenProvider.getExpirationTime(token);
        redisTokenBlacklistService.blackListToken(token, expirationTime);
        return LogoutResponse.builder()
                .message("Token successfully blacklisted")
                .token(token)
                .expiredIn(expirationTime)
                .build();
    }
}
