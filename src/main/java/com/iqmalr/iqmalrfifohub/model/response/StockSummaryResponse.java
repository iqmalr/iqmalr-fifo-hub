package com.iqmalr.iqmalrfifohub.model.response;

import java.util.List;
import java.util.UUID;

/** totalSlop is stock on racks (after filters). inTransitSlop left a warehouse and was not received yet, so no warehouse holds it. */
public record StockSummaryResponse(UUID productId, String sku, String name, long totalSlop, long cartons, long slopRest,
                                   long inTransitSlop, List<WarehouseStock> warehouses) {
    public record WarehouseStock(UUID warehouseId, String warehouseCode, long slop) {
    }
}
