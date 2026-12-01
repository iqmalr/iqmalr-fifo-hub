package com.iqmalr.iqmalrfifohub.model.request;

import jakarta.validation.constraints.NotBlank;

public record CustomerRequest(@NotBlank String code, @NotBlank String name, String address, String phone) {
}
