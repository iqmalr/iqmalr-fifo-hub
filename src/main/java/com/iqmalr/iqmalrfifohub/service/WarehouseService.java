package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.WarehouseRequest;
import com.iqmalr.iqmalrfifohub.model.response.WarehouseResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface WarehouseService {
    WarehouseResponse create(WarehouseRequest request);

    Page<WarehouseResponse> list(String q, Pageable pageable);

    WarehouseResponse get(UUID id);

    WarehouseResponse update(UUID id, WarehouseRequest request);

    void delete(UUID id);
}
