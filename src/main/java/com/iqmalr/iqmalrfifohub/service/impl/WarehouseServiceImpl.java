package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.WarehouseRequest;
import com.iqmalr.iqmalrfifohub.model.response.WarehouseResponse;
import com.iqmalr.iqmalrfifohub.repository.LocationRepository;
import com.iqmalr.iqmalrfifohub.repository.StockTransferRepository;
import com.iqmalr.iqmalrfifohub.repository.WarehouseRepository;
import com.iqmalr.iqmalrfifohub.service.WarehouseService;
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
public class WarehouseServiceImpl implements WarehouseService {
    private final WarehouseRepository warehouseRepository;
    private final LocationRepository locationRepository;
    private final StockTransferRepository stockTransferRepository;

    @Override
    @Transactional
    public WarehouseResponse create(WarehouseRequest request) {
        if (warehouseRepository.existsByCode(request.code())) {
            throw conflict("code already exists");
        }
        return WarehouseResponse.from(warehouseRepository.save(Warehouse.builder()
                .code(request.code()).name(request.name()).address(request.address()).build()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WarehouseResponse> list(String q, Pageable pageable) {
        return warehouseRepository.search(q, pageable).map(WarehouseResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseResponse get(UUID id) {
        return WarehouseResponse.from(find(id));
    }

    @Override
    @Transactional
    public WarehouseResponse update(UUID id, WarehouseRequest request) {
        Warehouse warehouse = find(id);
        if (!warehouse.getCode().equals(request.code())) {
            // the code is printed in delivery note and transfer numbers that already exist
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Warehouse code cannot change");
        }
        warehouse.setName(request.name());
        warehouse.setAddress(request.address());
        return WarehouseResponse.from(warehouse);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Warehouse warehouse = find(id);
        // A rack with stock cannot be deleted, so a warehouse without active racks holds no stock.
        if (locationRepository.existsByWarehouseIdAndDeletedAtIsNull(id)) {
            throw conflict("warehouse still has racks");
        }
        if (stockTransferRepository.existsByWarehouseAndStatus(id, TransferStatus.SHIPPED)) {
            throw conflict("warehouse still has a transfer in transit");
        }
        if (warehouseRepository.countByDeletedAtIsNull() <= 1) {
            throw conflict("cannot delete the last warehouse");
        }
        warehouseRepository.delete(warehouse);
    }

    private Warehouse find(UUID id) {
        return warehouseRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, Constant.WAREHOUSE_NOT_FOUND));
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
