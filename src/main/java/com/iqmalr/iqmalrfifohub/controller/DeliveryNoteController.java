package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.model.request.DeliveryNoteRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteListItem;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteResponse;
import com.iqmalr.iqmalrfifohub.service.DeliveryNoteService;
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

@Tag(name = "Delivery notes")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.DELIVERY_NOTES)
public class DeliveryNoteController {
    private final DeliveryNoteService service;

    @PreAuthorize(Roles.OPERATORS)
    @PostMapping
    public ResponseEntity<CommonResponse<DeliveryNoteResponse>> create(@Valid @RequestBody DeliveryNoteRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, service.create(request));
    }

    @GetMapping(ApiBash.GET_BY_ID)
    public ResponseEntity<CommonResponse<DeliveryNoteResponse>> get(@PathVariable UUID id) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, service.get(id));
    }

    @GetMapping
    public ResponseEntity<CommonResponse<List<DeliveryNoteListItem>>> list(
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, service.list(customerId, warehouseId, from, to,
                Paging.of(page, size, Sort.by(Sort.Direction.DESC, "issuedAt"))));
    }
}
