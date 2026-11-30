package com.iqmalr.iqmalrfifohub.security;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.service.TokenBlacklistService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final SecurityErrorHandler errorHandler;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws IOException, ServletException {
        String token = tokenProvider.resolveToken(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!tokenProvider.validateToken(token)) {
            errorHandler.write(response, HttpStatus.UNAUTHORIZED, Constant.TOKEN_INVALID);
            return;
        }
        if (tokenBlacklistService.isTokenBlacklisted(token)) {
            errorHandler.write(response, HttpStatus.UNAUTHORIZED, Constant.TOKEN_LOGGED_OUT);
            return;
        }
        String username = tokenProvider.getUserNameFromToken(token);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                username,
                null,
                List.of(new SimpleGrantedAuthority(tokenProvider.getRoleFromToken(token))));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        MDC.put(Constant.MDC_USER, username);
        filterChain.doFilter(request, response);
    }
}
