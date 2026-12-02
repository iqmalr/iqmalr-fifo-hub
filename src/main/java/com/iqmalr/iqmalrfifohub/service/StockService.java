package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.model.request.AdjustRequest;
import com.iqmalr.iqmalrfifohub.model.request.StockInRequest;
import com.iqmalr.iqmalrfifohub.model.response.MovementResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockEntryResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface StockService {
    List<StockEntryResponse> stockIn(StockInRequest request);

    StockEntryResponse adjust(AdjustRequest request);

    List<StockSummaryResponse> summary(UUID productId, UUID locationId, UUID warehouseId);

    List<StockEntryResponse> batches(UUID productId, UUID locationId, UUID warehouseId);

    Page<MovementResponse> movements(UUID productId, UUID locationId, UUID warehouseId, MovementType type, LocalDate from, LocalDate to, Pageable pageable);
}
