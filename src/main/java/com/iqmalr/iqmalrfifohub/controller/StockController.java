package com.iqmalr.iqmalrfifohub.controller;

import com.iqmalr.iqmalrfifohub.constant.ApiBash;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.constant.Roles;
import com.iqmalr.iqmalrfifohub.model.request.AdjustRequest;
import com.iqmalr.iqmalrfifohub.model.request.StockInRequest;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import com.iqmalr.iqmalrfifohub.model.response.MovementResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockEntryResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockSummaryResponse;
import com.iqmalr.iqmalrfifohub.service.StockService;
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

@Tag(name = "Stock")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiBash.STOCK)
public class StockController {
    private final StockService stockService;

    @PreAuthorize(Roles.OPERATORS)
    @PostMapping(ApiBash.STOCK_IN)
    public ResponseEntity<CommonResponse<List<StockEntryResponse>>> stockIn(@Valid @RequestBody StockInRequest request) {
        return CommonResponse.of(HttpStatus.CREATED, ApiBash.SUCCESS_CREATE, stockService.stockIn(request));
    }

    // Backdated receivedAt reorders FIFO retroactively: that batch becomes the oldest.
    @PreAuthorize(Roles.CORRECTORS)
    @PostMapping(ApiBash.STOCK_ADJUST)
    public ResponseEntity<CommonResponse<StockEntryResponse>> adjust(@Valid @RequestBody AdjustRequest request) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_UPDATE, stockService.adjust(request));
    }

    @GetMapping
    public ResponseEntity<CommonResponse<List<StockSummaryResponse>>> summary(
            @RequestParam(required = false) UUID productId, @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) UUID warehouseId) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, stockService.summary(productId, locationId, warehouseId));
    }

    @GetMapping(ApiBash.STOCK_BATCHES)
    public ResponseEntity<CommonResponse<List<StockEntryResponse>>> batches(
            @RequestParam(required = false) UUID productId, @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) UUID warehouseId) {
        return CommonResponse.of(HttpStatus.OK, ApiBash.SUCCESS_GET, stockService.batches(productId, locationId, warehouseId));
    }

    @GetMapping(ApiBash.STOCK_MOVEMENTS)
    public ResponseEntity<CommonResponse<List<MovementResponse>>> movements(
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return CommonResponse.page(ApiBash.SUCCESS_GET, stockService.movements(productId, locationId, warehouseId, type, from, to,
                Paging.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }
}
