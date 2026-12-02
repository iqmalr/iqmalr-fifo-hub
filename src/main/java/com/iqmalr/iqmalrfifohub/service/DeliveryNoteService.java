package com.iqmalr.iqmalrfifohub.service;

import com.iqmalr.iqmalrfifohub.model.request.DeliveryNoteRequest;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteListItem;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface DeliveryNoteService {
    DeliveryNoteResponse create(DeliveryNoteRequest request);

    DeliveryNoteResponse get(UUID id);

    Page<DeliveryNoteListItem> list(UUID customerId, UUID warehouseId, LocalDate from, LocalDate to, Pageable pageable);
}
