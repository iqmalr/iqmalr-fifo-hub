package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.model.request.TransferReceiveRequest;
import com.iqmalr.iqmalrfifohub.model.request.TransferRequest;
import com.iqmalr.iqmalrfifohub.model.response.TransferListItem;
import com.iqmalr.iqmalrfifohub.model.response.TransferResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface StockTransferService {
    TransferResponse ship(TransferRequest request);

    TransferResponse receive(UUID id, TransferReceiveRequest request);

    TransferResponse get(UUID id);

    Page<TransferListItem> list(UUID warehouseId, TransferStatus status, LocalDate from, LocalDate to, Pageable pageable);
}
