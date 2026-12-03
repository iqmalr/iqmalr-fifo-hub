package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import com.iqmalr.iqmalrfifohub.entity.StockTransfer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * items: what to take from which rack of the source warehouse.
 * received: where it was put in the destination warehouse; empty until the transfer is received.
 */
public record TransferResponse(
        UUID id, String number, TransferStatus status,
        UUID fromWarehouseId, String fromWarehouseCode, UUID toWarehouseId, String toWarehouseCode,
        LocalDateTime shippedAt, LocalDateTime receivedAt, String note,
        List<DeliveryNoteResponse.Item> items, List<DeliveryNoteResponse.Item> received) {
    public static TransferResponse from(StockTransfer t, List<StockMovement> out, List<StockMovement> in) {
        return new TransferResponse(t.getId(), t.getNumber(), t.getStatus(),
                t.getFromWarehouse().getId(), t.getFromWarehouse().getCode(), t.getToWarehouse().getId(), t.getToWarehouse().getCode(),
                t.getShippedAt(), t.getReceivedAt(), t.getNote(),
                DeliveryNoteResponse.itemsFrom(out), DeliveryNoteResponse.itemsFrom(in));
    }
}
