package com.iqmalr.iqmalrfifohub.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        String oldPassword,
        @NotBlank @Size(min = 8, max = 100) String newPassword) {
}
