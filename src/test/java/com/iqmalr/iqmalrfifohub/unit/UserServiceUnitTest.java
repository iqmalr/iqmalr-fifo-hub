package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.model.request.ChangePasswordRequest;
import com.iqmalr.iqmalrfifohub.model.request.CreateUserRequest;
import com.iqmalr.iqmalrfifohub.model.response.UserResponse;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import com.iqmalr.iqmalrfifohub.repository.WarehouseRepository;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserServiceUnitTest {
    private final UserAccountRepository repo = mock(UserAccountRepository.class);
    private final WarehouseRepository warehouses = mock(WarehouseRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final UserServiceImpl service = new UserServiceImpl(repo, warehouses, encoder, current);

    private int statusOf(Runnable r) {
        return assertThrows(ResponseStatusException.class, r::run).getStatusCode().value();
    }

    private UserAccount actor(UserRole role) {
        UserAccount a = TestData.user(role);
        when(current.get()).thenReturn(a);
        return a;
    }

    @Test
    void superAdminCreatesAnyRole_passwordIsHashed() {
        actor(UserRole.ROLE_SUPER_ADMIN);
        when(encoder.encode("password1")).thenReturn("HASH");
        UserResponse r = service.create(new CreateUserRequest("bob", "password1", UserRole.ROLE_MANAGER));
        assertEquals("ROLE_MANAGER", r.role());
        verify(repo).saveAndFlush(argThat(u -> u.getPassword().equals("HASH") && u.getUsername().equals("bob")));
    }

    @Test
    void warehouseAdminCanOnlyCreateStaff() {
        actor(UserRole.ROLE_WAREHOUSE_ADMIN);
        assertEquals(403, statusOf(() -> service.create(new CreateUserRequest("bob", "password1", UserRole.ROLE_MANAGER))));
        assertEquals(403, statusOf(() -> service.create(new CreateUserRequest("bob", "password1", UserRole.ROLE_SUPER_ADMIN))));
        assertDoesNotThrow(() -> service.create(new CreateUserRequest("bob", "password1", UserRole.ROLE_STAFF)));
    }

    @Test
    void duplicateUsernameIs409() {
        actor(UserRole.ROLE_SUPER_ADMIN);
        when(repo.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));
        assertEquals(409, statusOf(() -> service.create(new CreateUserRequest("bob", "password1", UserRole.ROLE_STAFF))));
    }

    @Test
    void listIsScopedByRole() {
        actor(UserRole.ROLE_SUPER_ADMIN);
        when(repo.findAll(any(org.springframework.data.domain.Pageable.class))).thenReturn(new PageImpl<>(List.of(TestData.user(UserRole.ROLE_MANAGER))));
        assertEquals(1, service.list(PageRequest.of(0, 5)).getTotalElements());
        verify(repo, never()).findByRole(any(), any());

        actor(UserRole.ROLE_WAREHOUSE_ADMIN);
        when(repo.findByRole(eq(UserRole.ROLE_STAFF), any())).thenReturn(new PageImpl<>(List.of()));
        service.list(PageRequest.of(0, 5));
        verify(repo).findByRole(eq(UserRole.ROLE_STAFF), any());
    }

    @Test
    void deactivateRules() {
        UserAccount sa = actor(UserRole.ROLE_SUPER_ADMIN);
        UserAccount staff = TestData.user(UserRole.ROLE_STAFF);
        when(repo.findById(staff.getId())).thenReturn(Optional.of(staff));
        service.deactivate(staff.getId());
        verify(repo).delete(staff);

        when(repo.findById(sa.getId())).thenReturn(Optional.of(sa));
        assertEquals(409, statusOf(() -> service.deactivate(sa.getId())));

        UserAccount other = TestData.user(UserRole.ROLE_SUPER_ADMIN);
        when(repo.findById(other.getId())).thenReturn(Optional.of(other));
        when(repo.countByRole(UserRole.ROLE_SUPER_ADMIN)).thenReturn(1L);
        assertEquals(409, statusOf(() -> service.deactivate(other.getId())));
        when(repo.countByRole(UserRole.ROLE_SUPER_ADMIN)).thenReturn(2L);
        assertDoesNotThrow(() -> service.deactivate(other.getId()));

        assertEquals(404, statusOf(() -> service.deactivate(UUID.randomUUID())));
    }

    @Test
    void warehouseAdminCannotDeactivateNonStaff() {
        actor(UserRole.ROLE_WAREHOUSE_ADMIN);
        UserAccount manager = TestData.user(UserRole.ROLE_MANAGER);
        when(repo.findById(manager.getId())).thenReturn(Optional.of(manager));
        assertEquals(403, statusOf(() -> service.deactivate(manager.getId())));
        verify(repo, never()).delete(any());
    }

    @Test
    void changePasswordOwnerNeedsCorrectOldPassword() {
        UserAccount me = actor(UserRole.ROLE_STAFF);
        when(repo.findById(me.getId())).thenReturn(Optional.of(me));
        when(encoder.matches("old", "hash")).thenReturn(true);
        when(encoder.matches("bad", "hash")).thenReturn(false);
        when(encoder.encode("newpassword")).thenReturn("NEW");

        assertEquals(400, statusOf(() -> service.changePassword(me.getId(), new ChangePasswordRequest(null, "newpassword"))));
        assertEquals(400, statusOf(() -> service.changePassword(me.getId(), new ChangePasswordRequest("bad", "newpassword"))));
        service.changePassword(me.getId(), new ChangePasswordRequest("old", "newpassword"));
        assertEquals("NEW", me.getPassword());
    }

    @Test
    void changePasswordForOthers() {
        UserAccount target = TestData.user(UserRole.ROLE_STAFF);
        when(repo.findById(target.getId())).thenReturn(Optional.of(target));
        when(encoder.encode(any())).thenReturn("NEW");

        actor(UserRole.ROLE_MANAGER);
        assertEquals(403, statusOf(() -> service.changePassword(target.getId(), new ChangePasswordRequest(null, "newpassword"))));
        actor(UserRole.ROLE_SUPER_ADMIN);
        service.changePassword(target.getId(), new ChangePasswordRequest(null, "newpassword"));
        assertEquals("NEW", target.getPassword());
    }

    @Test
    void currentUserResolvesFromSecurityContext() {
        UserAccountRepository r = mock(UserAccountRepository.class);
        UserAccount u = TestData.user(UserRole.ROLE_STAFF);
        when(r.findByUsername(u.getUsername())).thenReturn(Optional.of(u));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(u.getUsername(), null, List.of()));
        try {
            assertSame(u, new CurrentUser(r).get());
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("ghost", null, List.of()));
            when(r.findByUsername("ghost")).thenReturn(Optional.empty());
            assertEquals(HttpStatus.UNAUTHORIZED.value(), assertThrows(ResponseStatusException.class, () -> new CurrentUser(r).get()).getStatusCode().value());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
}
