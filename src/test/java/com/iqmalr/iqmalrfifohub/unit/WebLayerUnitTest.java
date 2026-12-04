package com.iqmalr.iqmalrfifohub.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iqmalr.iqmalrfifohub.config.AdminSeeder;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.exception.GlobalExceptionHandler;
import com.iqmalr.iqmalrfifohub.exception.InsufficientStockException;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.PagingResponse;
import com.iqmalr.iqmalrfifohub.model.response.ShortageResponse;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import com.iqmalr.iqmalrfifohub.security.JwtAuthenticationFilter;
import com.iqmalr.iqmalrfifohub.security.JwtTokenProvider;
import com.iqmalr.iqmalrfifohub.security.RequestIdFilter;
import com.iqmalr.iqmalrfifohub.security.SecurityErrorHandler;
import com.iqmalr.iqmalrfifohub.service.TokenBlacklistService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WebLayerUnitTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    void dummy(String s) {
    }

    @Test
    void validationListsFieldNames() throws Exception {
        BeanPropertyBindingResult br = new BeanPropertyBindingResult(new Object(), "req");
        br.addError(new FieldError("req", "username", "must not be blank"));
        MethodArgumentNotValidException e = new MethodArgumentNotValidException(
                new MethodParameter(getClass().getDeclaredMethod("dummy", String.class), 0), br);
        ResponseEntity<CommonResponse<Void>> r = handler.handleValidation(e);
        assertEquals(400, r.getStatusCode().value());
        assertTrue(r.getBody().getMessage().contains("username: must not be blank"));
    }

    @Test
    void statusMappings() {
        assertEquals(400, handler.handleMalformed(new IllegalArgumentException()).getStatusCode().value());
        ResponseEntity<CommonResponse<Void>> rs = handler.handleStatus(new ResponseStatusException(HttpStatus.CONFLICT, "dup"));
        assertEquals(409, rs.getStatusCode().value());
        assertEquals("dup", rs.getBody().getMessage());
        assertEquals("Invalid credentials", handler.handleBadCredentials(new BadCredentialsException("x")).getBody().getMessage());
        assertEquals(401, handler.handleAuthentication(new InsufficientAuthenticationException("x")).getStatusCode().value());
        assertEquals(403, handler.handleDenied(new AccessDeniedException("x")).getStatusCode().value());
        assertEquals(409, handler.handleIntegrity(new DataIntegrityViolationException("x")).getStatusCode().value());
    }

    @Test
    void insufficientStockIs422WithShortages() {
        var r = handler.handleStock(new InsufficientStockException(List.of(new ShortageResponse(UUID.randomUUID(), "S", "N", 5, 2, 0))));
        assertEquals(422, r.getStatusCode().value());
        assertEquals(1, r.getBody().getData().size());
    }

    @Test
    void unknownErrorsHideInternalsButFrameworkErrorsKeepStatus() {
        var internal = handler.handleOther(new IllegalStateException("db password is hunter2"));
        assertEquals(500, internal.getStatusCode().value());
        assertEquals("Internal server error", internal.getBody().getMessage());
        var framework = handler.handleOther(new HttpRequestMethodNotSupportedException("PUT"));
        assertEquals(405, framework.getStatusCode().value());
    }

    @Test
    void commonResponseBuildersAndPaging() {
        var page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 6);
        var r = CommonResponse.page("ok", page);
        assertEquals(2, r.getBody().getData().size());
        PagingResponse p = r.getBody().getPagination();
        assertEquals(3, p.getTotalPages());
        assertEquals(6L, p.getTotalElement());
        assertTrue(p.getHasNext());
        assertTrue(p.getHasPrevious());
        assertEquals(201, CommonResponse.of(HttpStatus.CREATED, "m", "d").getBody().getStatusCode());
    }

    // ---- security filters
    private final JwtTokenProvider jwt = mock(JwtTokenProvider.class);
    private final TokenBlacklistService blacklist = mock(TokenBlacklistService.class);
    private final SecurityErrorHandler errors = new SecurityErrorHandler(new ObjectMapper());
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwt, blacklist, errors);
    private final FilterChain chain = mock(FilterChain.class);

    private MockHttpServletRequest request(String header) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        if (header != null) {
            req.addHeader("Authorization", header);
        }
        when(jwt.resolveToken(header)).thenReturn(header == null ? null : header.substring(7));
        return req;
    }

    @Test
    void filterPassesThroughWithoutToken() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(request(null), res, chain);
        verify(chain).doFilter(any(), any());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void filterRejectsInvalidAndBlacklistedWithJsonAndStopsChain() throws Exception {
        when(jwt.validateToken("bad")).thenReturn(false);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(request("Bearer bad"), res, chain);
        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("\"statusCode\":401"));

        when(jwt.validateToken("out")).thenReturn(true);
        when(blacklist.isTokenBlacklisted("out")).thenReturn(true);
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(request("Bearer out"), res2, chain);
        assertEquals(401, res2.getStatus());
        assertTrue(res2.getContentAsString().contains("logged out"));
        verifyNoInteractions(chain);
    }

    @Test
    void filterAuthenticatesValidToken() throws Exception {
        when(jwt.validateToken("good")).thenReturn(true);
        when(blacklist.isTokenBlacklisted("good")).thenReturn(false);
        when(jwt.getUserNameFromToken("good")).thenReturn("alice");
        when(jwt.getRoleFromToken("good")).thenReturn("ROLE_MANAGER");
        filter.doFilter(request("Bearer good"), new MockHttpServletResponse(), chain);
        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertEquals("alice", auth.getName());
        assertEquals("ROLE_MANAGER", auth.getAuthorities().iterator().next().getAuthority());
        assertEquals("alice", MDC.get("user"));
        verify(chain).doFilter(any(), any());
    }

    @Test
    void securityErrorHandlerWrites401And403() throws Exception {
        MockHttpServletResponse a = new MockHttpServletResponse();
        errors.commence(new MockHttpServletRequest(), a, new InsufficientAuthenticationException("x"));
        assertEquals(401, a.getStatus());
        MockHttpServletResponse b = new MockHttpServletResponse();
        errors.handle(new MockHttpServletRequest(), b, new AccessDeniedException("x"));
        assertEquals(403, b.getStatus());
        assertTrue(b.getContentType().contains("application/json"));
    }

    @Test
    void requestIdFilterSetsHeaderAndClearsMdc() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        doAnswer(i -> {
            assertNotNull(MDC.get("requestId"));
            return null;
        }).when(chain).doFilter(any(), any());
        new RequestIdFilter().doFilter(new MockHttpServletRequest(), res, chain);
        assertEquals(8, res.getHeader("X-Request-Id").length());
        assertNull(MDC.get("requestId"));
    }

    // ---- first super admin
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    private AdminSeeder seeder(String u, String p) {
        AdminSeeder s = new AdminSeeder(users, encoder);
        ReflectionTestUtils.setField(s, "username", u);
        ReflectionTestUtils.setField(s, "password", p);
        return s;
    }

    @Test
    void seederCreatesSuperAdminOnlyWhenEmpty() {
        when(users.count()).thenReturn(3L);
        seeder("admin", "pw").run(null);
        verify(users, never()).save(any());

        when(users.count()).thenReturn(0L);
        when(encoder.encode("pw")).thenReturn("HASH");
        seeder("admin", "pw").run(null);
        verify(users).save(argThat((UserAccount u) -> u.getRole() == UserRole.ROLE_SUPER_ADMIN && u.getPassword().equals("HASH")));

        assertThrows(IllegalStateException.class, () -> seeder("", "").run(null));
        assertThrows(IllegalStateException.class, () -> seeder("admin", " ").run(null));
    }
}
