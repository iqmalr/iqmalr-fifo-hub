package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.StockEntry;

import java.time.LocalDateTime;
import java.util.UUID;

public record StockEntryResponse(
        UUID id, UUID productId, String sku, String productName, UUID locationId, String locationCode,
        int quantityReceived, int quantityRemaining, int remainingCartons, int remainingSlopRest,
        LocalDateTime receivedAt, Integer exciseYear, String reference,
        UUID warehouseId, String warehouseCode) {
    public static StockEntryResponse from(StockEntry e) {
        int per = e.getProduct().getSlopPerCarton();
        int rem = e.getQuantityRemaining();
        return new StockEntryResponse(e.getId(), e.getProduct().getId(), e.getProduct().getSku(), e.getProduct().getName(),
                e.getLocation().getId(), e.getLocation().getCode(), e.getQuantityReceived(), rem, rem / per, rem % per,
                e.getReceivedAt(), e.getExciseYear(), e.getReference(),
                e.getLocation().getWarehouse().getId(), e.getLocation().getWarehouse().getCode());
    }
}
