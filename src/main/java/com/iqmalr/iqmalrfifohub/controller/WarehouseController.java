package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.model.request.WarehouseRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.WarehouseResponse;
import com.iqmalr.iqmalrfifohub.service.WarehouseService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Warehouses")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.WAREHOUSES)
public class WarehouseController {
    private final WarehouseService service;

    @PreAuthorize(Roles.SUPER_ADMIN_ONLY)
    @PostMapping
    public ResponseEntity<CommonResponse<WarehouseResponse>> create(@Valid @RequestBody WarehouseRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, service.create(request));
    }

    @GetMapping
    public ResponseEntity<CommonResponse<List<WarehouseResponse>>> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, service.list(q, Paging.of(page, size, Sort.by("code"))));
    }

    @GetMapping(ApiBash.GET_BY_ID)
    public ResponseEntity<CommonResponse<WarehouseResponse>> get(@PathVariable UUID id) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, service.get(id));
    }

    @PreAuthorize(Roles.SUPER_ADMIN_ONLY)
    @PutMapping(ApiBash.UPDATE)
    public ResponseEntity<CommonResponse<WarehouseResponse>> update(@PathVariable UUID id, @Valid @RequestBody WarehouseRequest request) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_UPDATE, service.update(id, request));
    }

    @PreAuthorize(Roles.SUPER_ADMIN_ONLY)
    @DeleteMapping(ApiBash.DELETE)
    public ResponseEntity<CommonResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_DELETE, null);
    }
}
