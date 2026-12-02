package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.DeliveryNote;

import java.time.LocalDateTime;
import java.util.UUID;

public record DeliveryNoteListItem(UUID id, String number, String customerCode, String customerName, LocalDateTime issuedAt, String note,
                                   String warehouseCode) {
    public static DeliveryNoteListItem from(DeliveryNote n) {
        return new DeliveryNoteListItem(n.getId(), n.getNumber(), n.getCustomer().getCode(), n.getCustomer().getName(),
                n.getIssuedAt(), n.getNote(), n.getWarehouse().getCode());
    }
}
