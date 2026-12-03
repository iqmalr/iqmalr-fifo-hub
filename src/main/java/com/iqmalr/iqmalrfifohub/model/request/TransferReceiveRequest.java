package com.iqmalr.iqmalrfifohub.model.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** One rack per shipped product. The whole shipment is received at once. */
public record TransferReceiveRequest(@NotEmpty @Valid List<Item> items) {
    public record Item(@NotNull UUID productId, @NotNull UUID locationId) {
    }
}
