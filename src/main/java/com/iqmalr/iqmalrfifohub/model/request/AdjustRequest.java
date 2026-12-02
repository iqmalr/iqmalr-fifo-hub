package com.iqmalr.iqmalrfifohub.model.request;

import com.iqmalr.iqmalrfifohub.constant.AdjustDirection;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Quantity is always in slop. */
public record AdjustRequest(
        @NotNull UUID stockEntryId,
        @NotNull AdjustDirection direction,
        @NotNull @Min(1) Integer quantity,
        @NotBlank String reason) {
}
