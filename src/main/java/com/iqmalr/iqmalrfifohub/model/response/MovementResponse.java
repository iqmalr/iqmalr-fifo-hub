package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.constant.AdjustDirection;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;

import java.time.LocalDateTime;
import java.util.UUID;

public record MovementResponse(
        UUID id, UUID stockEntryId, UUID productId, String sku, String locationCode, MovementType type,
        AdjustDirection direction, int quantity, String deliveryNoteNumber, String reason, String reference,
        UUID createdBy, LocalDateTime createdAt,
        String warehouseCode, String transferNumber) {
    public static MovementResponse from(StockMovement m) {
        return new MovementResponse(m.getId(), m.getStockEntry().getId(), m.getStockEntry().getProduct().getId(),
                m.getStockEntry().getProduct().getSku(), m.getStockEntry().getLocation().getCode(), m.getType(),
                m.getDirection(), m.getQuantity(), m.getDeliveryNote() == null ? null : m.getDeliveryNote().getNumber(),
                m.getReason(), m.getReference(), m.getCreatedBy(), m.getCreatedAt(),
                m.getStockEntry().getLocation().getWarehouse().getCode(), m.getTransfer() == null ? null : m.getTransfer().getNumber());
    }
}
