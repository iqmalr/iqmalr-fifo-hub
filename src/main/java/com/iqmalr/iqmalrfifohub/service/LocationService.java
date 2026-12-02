package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.LocationRequest;
import com.iqmalr.iqmalrfifohub.model.response.LocationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface LocationService {
    LocationResponse create(LocationRequest request);

    Page<LocationResponse> list(String q, UUID warehouseId, Pageable pageable);

    LocationResponse get(UUID id);

    LocationResponse update(UUID id, LocationRequest request);

    void delete(UUID id);
}
