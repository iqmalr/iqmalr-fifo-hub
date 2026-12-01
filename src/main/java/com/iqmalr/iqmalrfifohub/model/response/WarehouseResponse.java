package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.Warehouse;

import java.util.UUID;

public record WarehouseResponse(UUID id, String code, String name, String address) {
    public static WarehouseResponse from(Warehouse w) {
        return new WarehouseResponse(w.getId(), w.getCode(), w.getName(), w.getAddress());
    }
}
