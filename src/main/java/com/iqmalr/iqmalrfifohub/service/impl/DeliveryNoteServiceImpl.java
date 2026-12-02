package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.entity.Customer;
import com.iqmalr.iqmalrfifohub.entity.DeliveryNote;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.DeliveryNoteRequest;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteListItem;
import com.iqmalr.iqmalrfifohub.model.response.DeliveryNoteResponse;
import com.iqmalr.iqmalrfifohub.repository.CustomerRepository;
import com.iqmalr.iqmalrfifohub.repository.DeliveryNoteRepository;
import com.iqmalr.iqmalrfifohub.repository.StockMovementRepository;
import com.iqmalr.iqmalrfifohub.repository.StockSpecifications;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.DeliveryNoteService;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeliveryNoteServiceImpl implements DeliveryNoteService {
    private final CustomerRepository customerRepository;
    private final StockMovementRepository stockMovementRepository;
    private final DeliveryNoteRepository deliveryNoteRepository;
    private final DocumentNumberGenerator numberGenerator;
    private final FifoAllocator fifoAllocator;
    private final WarehouseAccess warehouseAccess;
    private final CurrentUser currentUser;
    private final Clock clock;

    @Override
    @Transactional
    public DeliveryNoteResponse create(DeliveryNoteRequest request) {
        UserAccount user = currentUser.get();
        LocalDateTime now = LocalDateTime.now(clock);
        Warehouse warehouse = warehouseAccess.resolve(request.warehouseId());
        warehouseAccess.check(user, warehouse);
        Customer customer = customerRepository.findByIdAndDeletedAtIsNull(request.customerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
        // Locks the products, checks stock in this warehouse and takes it oldest batch first. Throws before anything is saved.
        List<FifoAllocator.Take> takes = fifoAllocator.take(warehouse, request.items());
        DeliveryNote note = deliveryNoteRepository.save(DeliveryNote.builder()
                .number(numberGenerator.next(Constant.DELIVERY_NOTE_CODE, warehouse.getCode(), now))
                .customer(customer).warehouse(warehouse).issuedAt(now)
                .note(request.note()).createdBy(user.getId()).build());
        List<StockMovement> movements = new ArrayList<>();
        for (FifoAllocator.Take take : takes) {
            movements.add(stockMovementRepository.save(StockMovement.builder()
                    .stockEntry(take.entry()).type(MovementType.OUT).quantity(take.quantity())
                    .deliveryNote(note).createdBy(user.getId()).build()));
        }
        return toResponse(note, movements);
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryNoteResponse get(UUID id) {
        DeliveryNote note = deliveryNoteRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery note not found"));
        return toResponse(note, stockMovementRepository.findByDeliveryNote(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DeliveryNoteListItem> list(UUID customerId, UUID warehouseId, LocalDate from, LocalDate to, Pageable pageable) {
        return deliveryNoteRepository.findAll(StockSpecifications.notes(customerId, warehouseId, from, to), pageable)
                .map(DeliveryNoteListItem::from);
    }

    private static DeliveryNoteResponse toResponse(DeliveryNote note, List<StockMovement> movements) {
        Customer c = note.getCustomer();
        return new DeliveryNoteResponse(note.getId(), note.getNumber(), c.getId(), c.getCode(), c.getName(),
                note.getIssuedAt(), note.getNote(), DeliveryNoteResponse.itemsFrom(movements),
                note.getWarehouse().getId(), note.getWarehouse().getCode());
    }
}
