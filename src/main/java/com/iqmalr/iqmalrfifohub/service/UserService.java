package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.ChangePasswordRequest;
import com.iqmalr.iqmalrfifohub.model.request.CreateUserRequest;
import com.iqmalr.iqmalrfifohub.model.request.UserWarehousesRequest;
import com.iqmalr.iqmalrfifohub.model.response.UserResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface UserService {
    UserResponse create(CreateUserRequest request);

    Page<UserResponse> list(Pageable pageable);

    void deactivate(UUID id);

    void changePassword(UUID id, ChangePasswordRequest request);

    UserResponse setWarehouses(UUID id, UserWarehousesRequest request);
}
