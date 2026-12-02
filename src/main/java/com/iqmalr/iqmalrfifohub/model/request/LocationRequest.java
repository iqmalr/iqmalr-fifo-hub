package com.iqmalr.iqmalrfifohub.model.request;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record LocationRequest(
        @NotBlank @Pattern(regexp = Constant.LOCATION_CODE_REGEX, message = "must match ZONE-AISLE-BAY-LEVEL, e.g. A-01-03-2") String code,
        String description,
        @Min(0) Integer capacity,
        // Optional while only one warehouse exists. Cannot change on update.
        UUID warehouseId) {
}
