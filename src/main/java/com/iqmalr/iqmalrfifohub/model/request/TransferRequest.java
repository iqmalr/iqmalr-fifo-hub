package com.iqmalr.iqmalrfifohub.model.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Ship stock out of one warehouse towards another. Items have the same shape as delivery note items. */
public record TransferRequest(
        @NotNull UUID fromWarehouseId,
        @NotNull UUID toWarehouseId,
        String note,
        @NotEmpty @Valid List<DeliveryNoteRequest.Item> items) {
}
