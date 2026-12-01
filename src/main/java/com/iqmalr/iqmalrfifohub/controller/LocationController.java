package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.model.request.LocationRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.LocationResponse;
import com.iqmalr.iqmalrfifohub.service.LocationService;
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

@Tag(name = "Locations")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.LOCATIONS)
public class LocationController {
    private final LocationService service;

    @PreAuthorize(Roles.ADMINS)
    @PostMapping
    public ResponseEntity<CommonResponse<LocationResponse>> create(@Valid @RequestBody LocationRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, service.create(request));
    }

    @GetMapping
    public ResponseEntity<CommonResponse<List<LocationResponse>>> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, service.list(q, warehouseId, Paging.of(page, size, Sort.by("code"))));
    }

    @GetMapping(ApiBash.GET_BY_ID)
    public ResponseEntity<CommonResponse<LocationResponse>> get(@PathVariable UUID id) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, service.get(id));
    }

    @PreAuthorize(Roles.ADMINS)
    @PutMapping(ApiBash.UPDATE)
    public ResponseEntity<CommonResponse<LocationResponse>> update(@PathVariable UUID id, @Valid @RequestBody LocationRequest request) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_UPDATE, service.update(id, request));
    }

    @PreAuthorize(Roles.ADMINS)
    @DeleteMapping(ApiBash.DELETE)
    public ResponseEntity<CommonResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_DELETE, null);
    }
}
