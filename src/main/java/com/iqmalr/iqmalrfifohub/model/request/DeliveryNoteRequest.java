package com.iqmalr.iqmalrfifohub.model.request;

import com.iqmalr.iqmalrfifohub.constant.QuantityUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** warehouseId is optional while only one warehouse exists; stock is taken from that warehouse only. */
public record DeliveryNoteRequest(@NotNull UUID customerId, UUID warehouseId, String note, @NotEmpty @Valid List<Item> items) {
    public record Item(@NotNull UUID productId, @NotNull @Min(1) Integer quantity, @NotNull QuantityUnit unit) {
    }
}
