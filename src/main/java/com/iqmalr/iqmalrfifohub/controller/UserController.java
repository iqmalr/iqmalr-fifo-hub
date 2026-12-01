package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.model.request.ChangePasswordRequest;
import com.iqmalr.iqmalrfifohub.model.request.CreateUserRequest;
import com.iqmalr.iqmalrfifohub.model.request.UserWarehousesRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.UserResponse;
import com.iqmalr.iqmalrfifohub.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Users")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.USERS)
public class UserController {
    private final UserService userService;

    @PreAuthorize(Roles.ADMINS)
    @PostMapping
    public ResponseEntity<CommonResponse<UserResponse>> create(@Valid @RequestBody CreateUserRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, userService.create(request));
    }

    @PreAuthorize(Roles.ADMINS)
    @GetMapping
    public ResponseEntity<CommonResponse<List<UserResponse>>> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, userService.list(Paging.of(page, size)));
    }

    @PreAuthorize(Roles.ADMINS)
    @PatchMapping(ApiBash.DEACTIVATE)
    public ResponseEntity<CommonResponse<Void>> deactivate(@PathVariable UUID id) {
        userService.deactivate(id);
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_DEACTIVATE, null);
    }

    @PreAuthorize(Roles.SUPER_ADMIN_ONLY)
    @PutMapping(ApiBash.USER_WAREHOUSES)
    public ResponseEntity<CommonResponse<UserResponse>> setWarehouses(@PathVariable UUID id, @Valid @RequestBody UserWarehousesRequest request) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_UPDATE, userService.setWarehouses(id, request));
    }

    // Any logged-in user may call this; the service allows only the owner or a super admin.
    @PatchMapping(ApiBash.PASSWORD)
    public ResponseEntity<CommonResponse<Void>> changePassword(@PathVariable UUID id, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(id, request);
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_PASSWORD, null);
    }
}
