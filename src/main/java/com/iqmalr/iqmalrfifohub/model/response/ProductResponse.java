package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.Product;

import java.util.UUID;

public record ProductResponse(UUID id, String sku, String name, String category, String unit, Integer slopPerCarton) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getCategory(), p.getUnit(), p.getSlopPerCarton());
    }
}
