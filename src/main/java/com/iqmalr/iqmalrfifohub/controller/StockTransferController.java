package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.model.request.TransferReceiveRequest;
import com.iqmalr.iqmalrfifohub.model.request.TransferRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.TransferListItem;
import com.iqmalr.iqmalrfifohub.model.response.TransferResponse;
import com.iqmalr.iqmalrfifohub.service.StockTransferService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Stock transfers")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.STOCK_TRANSFERS)
public class StockTransferController {
    private final StockTransferService service;

    @PreAuthorize(Roles.ADMINS)
    @PostMapping
    public ResponseEntity<CommonResponse<TransferResponse>> ship(@Valid @RequestBody TransferRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, service.ship(request));
    }

    @PreAuthorize(Roles.OPERATORS)
    @PostMapping(ApiBash.RECEIVE)
    public ResponseEntity<CommonResponse<TransferResponse>> receive(@PathVariable UUID id, @Valid @RequestBody TransferReceiveRequest request) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_UPDATE, service.receive(id, request));
    }

    @GetMapping(ApiBash.GET_BY_ID)
    public ResponseEntity<CommonResponse<TransferResponse>> get(@PathVariable UUID id) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, service.get(id));
    }

    // status=SHIPPED lists what is still on the road.
    @GetMapping
    public ResponseEntity<CommonResponse<List<TransferListItem>>> list(
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) TransferStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, service.list(warehouseId, status, from, to,
                Paging.of(page, size, Sort.by(Sort.Direction.DESC, "shippedAt"))));
    }
}
