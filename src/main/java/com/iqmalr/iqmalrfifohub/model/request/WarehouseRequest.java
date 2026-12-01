package com.iqmalr.iqmalrfifohub.model.request;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record WarehouseRequest(
        @NotBlank @Size(max = 20)
        @Pattern(regexp = Constant.WAREHOUSE_CODE_REGEX, message = "must be uppercase letters, digits and dashes, e.g. GDG-02") String code,
        @NotBlank String name,
        String address) {
}
