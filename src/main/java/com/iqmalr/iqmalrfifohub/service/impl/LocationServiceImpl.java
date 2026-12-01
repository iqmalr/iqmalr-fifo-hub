package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.entity.Location;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.LocationRequest;
import com.iqmalr.iqmalrfifohub.model.response.LocationResponse;
import com.iqmalr.iqmalrfifohub.repository.LocationRepository;
import com.iqmalr.iqmalrfifohub.repository.StockEntryRepository;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.LocationService;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LocationServiceImpl implements LocationService {
    private final LocationRepository locationRepository;
    private final StockEntryRepository stockEntryRepository;
    private final WarehouseAccess warehouseAccess;
    private final CurrentUser currentUser;

    @Override
    @Transactional
    public LocationResponse create(LocationRequest request) {
        Warehouse warehouse = warehouseAccess.resolve(request.warehouseId());
        warehouseAccess.check(currentUser.get(), warehouse);
        if (locationRepository.existsByWarehouseIdAndCode(warehouse.getId(), request.code())) {
            throw conflict("code already exists in this warehouse");
        }
        Location location = Location.builder().warehouse(warehouse).build();
        apply(location, request);
        return LocationResponse.from(locationRepository.save(location));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LocationResponse> list(String q, UUID warehouseId, Pageable pageable) {
        Page<Location> page = warehouseId == null
                ? locationRepository.search(q, pageable)
                : locationRepository.searchInWarehouse(q, warehouseId, pageable);
        return page.map(LocationResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public LocationResponse get(UUID id) {
        return LocationResponse.from(find(id));
    }

    @Override
    @Transactional
    public LocationResponse update(UUID id, LocationRequest request) {
        Location location = find(id);
        UUID warehouseId = location.getWarehouse().getId();
        if (request.warehouseId() != null && !request.warehouseId().equals(warehouseId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A rack cannot move to another warehouse; transfer its stock instead");
        }
        warehouseAccess.check(currentUser.get(), location.getWarehouse());
        if (locationRepository.existsByWarehouseIdAndCodeAndIdNot(warehouseId, request.code(), id)) {
            throw conflict("code already exists in this warehouse");
        }
        apply(location, request);
        return LocationResponse.from(location);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Location location = find(id);
        warehouseAccess.check(currentUser.get(), location.getWarehouse());
        if (stockEntryRepository.existsByLocationIdAndQuantityRemainingGreaterThan(id, 0)) {
            throw conflict("location still has stock");
        }
        locationRepository.delete(location);
    }

    private Location find(UUID id) {
        return locationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Location not found"));
    }

    private static void apply(Location location, LocationRequest request) {
        location.setCode(request.code());
        location.setDescription(request.description());
        location.setCapacity(request.capacity());
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
