package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.model.request.AuthRequest;
import com.iqmalr.iqmalrfifohub.model.response.AuthResponse;
import com.iqmalr.iqmalrfifohub.model.response.LogoutResponse;
import com.iqmalr.iqmalrfifohub.security.JwtTokenProvider;
import com.iqmalr.iqmalrfifohub.service.TokenBlacklistService;
import com.iqmalr.iqmalrfifohub.service.impl.AuthServiceImpl;
import com.iqmalr.iqmalrfifohub.service.impl.UserDetailsServiceImpl;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceUnitTest {
    private final JwtTokenProvider jwt = mock(JwtTokenProvider.class);
    private final TokenBlacklistService blacklist = mock(TokenBlacklistService.class);
    private final AuthenticationManager manager = mock(AuthenticationManager.class);
    private final AuthServiceImpl service = new AuthServiceImpl(jwt, blacklist, manager);

    @Test
    void loginReturnsTokenAndRole() {
        UserAccount user = TestData.user(UserRole.ROLE_MANAGER);
        when(manager.authenticate(any())).thenReturn(new UsernamePasswordAuthenticationToken(user, null));
        when(jwt.generateToken(user.getUsername(), "ROLE_MANAGER")).thenReturn("tok");
        AuthResponse r = service.login(new AuthRequest(user.getUsername(), "pw"));
        assertEquals("tok", r.getAccessToken());
        assertEquals("ROLE_MANAGER", r.getRole());
    }

    @Test
    void loginPropagatesBadCredentials() {
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("x"));
        assertThrows(BadCredentialsException.class, () -> service.login(new AuthRequest("a", "b")));
    }

    @Test
    void logoutBlacklistsTokenForItsRemainingLifetime() {
        when(jwt.resolveToken("Bearer t")).thenReturn("t");
        when(jwt.validateToken("t")).thenReturn(true);
        when(jwt.getExpirationTime("t")).thenReturn(1234L);
        LogoutResponse r = service.logout("Bearer t");
        verify(blacklist).blackListToken("t", 1234L);
        assertEquals(1234L, r.getExpiredIn());
    }

    @Test
    void logoutRejectsMissingOrInvalidToken() {
        when(jwt.resolveToken(null)).thenReturn(null);
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.logout(null)).getStatusCode().value());
        when(jwt.resolveToken("Bearer bad")).thenReturn("bad");
        when(jwt.validateToken("bad")).thenReturn(false);
        assertThrows(ResponseStatusException.class, () -> service.logout("Bearer bad"));
        verifyNoInteractions(blacklist);
    }

    @Test
    void userDetailsServiceLoadsOrThrows() {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        UserDetailsServiceImpl uds = new UserDetailsServiceImpl(repo);
        UserAccount u = TestData.user(UserRole.ROLE_STAFF);
        when(repo.findByUsername("a")).thenReturn(Optional.of(u));
        when(repo.findByUsername("b")).thenReturn(Optional.empty());
        assertSame(u, uds.loadUserByUsername("a"));
        assertThrows(UsernameNotFoundException.class, () -> uds.loadUserByUsername("b"));
    }

    @Test
    void userAccountEnabledOnlyWhenNotDeleted() {
        UserAccount u = TestData.user(UserRole.ROLE_STAFF);
        assertTrue(u.isEnabled());
        u.setDeletedAt(TestData.NOW);
        assertFalse(u.isEnabled());
        assertEquals("ROLE_STAFF", u.getAuthorities().iterator().next().getAuthority());
    }
}
