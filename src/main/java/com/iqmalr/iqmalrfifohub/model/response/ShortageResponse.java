package com.iqmalr.iqmalrfifohub.model.response;

import java.util.UUID;

/** availableSlop is what the requested warehouse holds; availableElsewhereSlop is what the other warehouses hold. */
public record ShortageResponse(UUID productId, String sku, String name, int requestedSlop, int availableSlop, long availableElsewhereSlop) {
}
