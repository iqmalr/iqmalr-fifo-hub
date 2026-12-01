package com.iqmalr.iqmalrfifohub.model.request;

import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

/** Replaces the whole assignment. An empty set removes all write access. */
public record UserWarehousesRequest(@NotNull Set<@NotNull UUID> warehouseIds) {
}
