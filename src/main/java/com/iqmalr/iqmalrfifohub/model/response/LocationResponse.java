package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.Location;

import java.util.UUID;

public record LocationResponse(UUID id, String code, String description, Integer capacity, UUID warehouseId, String warehouseCode) {
    public static LocationResponse from(Location l) {
        return new LocationResponse(l.getId(), l.getCode(), l.getDescription(), l.getCapacity(),
                l.getWarehouse().getId(), l.getWarehouse().getCode());
    }
}
