package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.ChangePasswordRequest;
import com.iqmalr.iqmalrfifohub.model.request.CreateUserRequest;
import com.iqmalr.iqmalrfifohub.model.request.UserWarehousesRequest;
import com.iqmalr.iqmalrfifohub.model.response.UserResponse;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import com.iqmalr.iqmalrfifohub.repository.WarehouseRepository;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserAccountRepository userAccountRepository;
    private final WarehouseRepository warehouseRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;

    @Override
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        UserAccount actor = currentUser.get();
        if (actor.getRole() != UserRole.ROLE_SUPER_ADMIN && request.role() != UserRole.ROLE_STAFF) {
            throw forbidden();
        }
        UserAccount user = UserAccount.builder()
                .username(request.username())
                .password(passwordEncoder.encode(request.password()))
                .role(request.role())
                .build();
        if (actor.getRole() != UserRole.ROLE_SUPER_ADMIN) {
            // a warehouse admin hires staff for their own warehouses
            user.getWarehouses().addAll(actor.getWarehouses());
        } else if (request.role() == UserRole.ROLE_WAREHOUSE_ADMIN || request.role() == UserRole.ROLE_STAFF) {
            // With one warehouse there is nothing to choose. With several, the super admin assigns explicitly afterwards.
            List<Warehouse> active = warehouseRepository.findByDeletedAtIsNull();
            if (active.size() == 1) {
                user.getWarehouses().add(active.get(0));
            }
        }
        try {
            userAccountRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // only the unique username can violate here: all other columns are validated before
            throw new ResponseStatusException(HttpStatus.CONFLICT, Constant.USERNAME_DUPLICATE);
        }
        return UserResponse.from(user);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable pageable) {
        UserAccount actor = currentUser.get();
        Page<UserAccount> page = actor.getRole() == UserRole.ROLE_SUPER_ADMIN
                ? userAccountRepository.findAll(pageable)
                : userAccountRepository.findByRole(UserRole.ROLE_STAFF, pageable);
        return page.map(UserResponse::from);
    }

    @Override
    @Transactional
    public void deactivate(UUID id) {
        UserAccount actor = currentUser.get();
        UserAccount target = find(id);
        if (actor.getRole() != UserRole.ROLE_SUPER_ADMIN && target.getRole() != UserRole.ROLE_STAFF) {
            throw forbidden();
        }
        if (target.getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot deactivate yourself");
        }
        if (target.getRole() == UserRole.ROLE_SUPER_ADMIN && userAccountRepository.countByRole(UserRole.ROLE_SUPER_ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot deactivate the last super admin");
        }
        // shortcut: tokens of a deactivated account stay valid until they expire (max JWT_EXPIRATION); checking status per request costs one query each, add it when that window matters.
        userAccountRepository.delete(target);
    }

    @Override
    @Transactional
    public void changePassword(UUID id, ChangePasswordRequest request) {
        UserAccount actor = currentUser.get();
        UserAccount target = find(id);
        boolean owner = target.getId().equals(actor.getId());
        if (!owner && actor.getRole() != UserRole.ROLE_SUPER_ADMIN) {
            throw forbidden();
        }
        if (owner && (request.oldPassword() == null
                || !passwordEncoder.matches(request.oldPassword(), target.getPassword()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Old password is wrong");
        }
        target.setPassword(passwordEncoder.encode(request.newPassword()));
    }

    @Override
    @Transactional
    public UserResponse setWarehouses(UUID id, UserWarehousesRequest request) {
        UserAccount target = find(id);
        List<Warehouse> warehouses = warehouseRepository.findAllById(request.warehouseIds());
        if (warehouses.size() != request.warehouseIds().size() || warehouses.stream().anyMatch(w -> w.getDeletedAt() != null)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, Constant.WAREHOUSE_NOT_FOUND);
        }
        target.getWarehouses().clear();
        target.getWarehouses().addAll(warehouses);
        return UserResponse.from(target);
    }

    private UserAccount find(UUID id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, Constant.USER_NOT_FOUND));
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, Constant.ACCESS_DENIED);
    }
}
