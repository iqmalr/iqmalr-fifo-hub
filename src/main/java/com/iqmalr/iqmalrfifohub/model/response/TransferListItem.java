package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.entity.StockTransfer;

import java.time.LocalDateTime;
import java.util.UUID;

public record TransferListItem(UUID id, String number, TransferStatus status, String fromWarehouseCode, String toWarehouseCode,
                               LocalDateTime shippedAt, LocalDateTime receivedAt, String note) {
    public static TransferListItem from(StockTransfer t) {
        return new TransferListItem(t.getId(), t.getNumber(), t.getStatus(), t.getFromWarehouse().getCode(),
                t.getToWarehouse().getCode(), t.getShippedAt(), t.getReceivedAt(), t.getNote());
    }
}
