package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.entity.Location;
import com.iqmalr.iqmalrfifohub.entity.StockEntry;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import com.iqmalr.iqmalrfifohub.entity.StockTransfer;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.TransferReceiveRequest;
import com.iqmalr.iqmalrfifohub.model.request.TransferRequest;
import com.iqmalr.iqmalrfifohub.model.response.TransferListItem;
import com.iqmalr.iqmalrfifohub.model.response.TransferResponse;
import com.iqmalr.iqmalrfifohub.repository.LocationRepository;
import com.iqmalr.iqmalrfifohub.repository.ProductRepository;
import com.iqmalr.iqmalrfifohub.repository.StockEntryRepository;
import com.iqmalr.iqmalrfifohub.repository.StockMovementRepository;
import com.iqmalr.iqmalrfifohub.repository.StockSpecifications;
import com.iqmalr.iqmalrfifohub.repository.StockTransferRepository;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.StockTransferService;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StockTransferServiceImpl implements StockTransferService {
    private final StockTransferRepository stockTransferRepository;
    private final StockEntryRepository stockEntryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;
    private final LocationRepository locationRepository;
    private final DocumentNumberGenerator numberGenerator;
    private final FifoAllocator fifoAllocator;
    private final WarehouseAccess warehouseAccess;
    private final CurrentUser currentUser;
    private final Clock clock;

    // Step 1: stock leaves the source warehouse. Until it is received it belongs to no warehouse and cannot be sold.
    @Override
    @Transactional
    public TransferResponse ship(TransferRequest request) {
        UserAccount user = currentUser.get();
        LocalDateTime now = LocalDateTime.now(clock);
        if (request.fromWarehouseId().equals(request.toWarehouseId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination warehouse must differ");
        }
        Warehouse from = warehouseAccess.resolve(request.fromWarehouseId());
        Warehouse to = warehouseAccess.resolve(request.toWarehouseId());
        warehouseAccess.check(user, from);
        List<FifoAllocator.Take> takes = fifoAllocator.take(from, request.items());
        StockTransfer transfer = stockTransferRepository.save(StockTransfer.builder()
                .number(numberGenerator.next(Constant.TRANSFER_CODE, from.getCode(), now))
                .fromWarehouse(from).toWarehouse(to).status(TransferStatus.SHIPPED)
                .shippedAt(now).shippedBy(user.getId()).note(request.note()).build());
        List<StockMovement> out = new ArrayList<>();
        for (FifoAllocator.Take take : takes) {
            out.add(stockMovementRepository.save(StockMovement.builder()
                    .stockEntry(take.entry()).type(MovementType.TRANSFER_OUT).quantity(take.quantity())
                    .transfer(transfer).reference(transfer.getNumber()).createdBy(user.getId()).build()));
        }
        return TransferResponse.from(transfer, out, List.of());
    }

    // Step 2: the destination warehouse puts the whole shipment on its racks.
    @Override
    @Transactional
    public TransferResponse receive(UUID id, TransferReceiveRequest request) {
        UserAccount user = currentUser.get();
        // Transfer row first, then products in sorted order. Nothing else locks a transfer row, so this cannot deadlock.
        StockTransfer transfer = stockTransferRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transfer not found"));
        if (transfer.getStatus() != TransferStatus.SHIPPED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transfer was already received");
        }
        warehouseAccess.check(user, transfer.getToWarehouse());
        List<StockMovement> out = stockMovementRepository.findByTransfer(id, MovementType.TRANSFER_OUT);

        Map<UUID, UUID> rackByProduct = new HashMap<>();
        for (TransferReceiveRequest.Item item : request.items()) {
            if (rackByProduct.put(item.productId(), item.locationId()) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate product in items");
            }
        }
        Set<UUID> shipped = out.stream().map(m -> m.getStockEntry().getProduct().getId()).collect(Collectors.toSet());
        if (!shipped.equals(rackByProduct.keySet())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Items must list every shipped product exactly once; partial receipt is not supported");
        }
        shipped.stream().sorted().forEach(productId -> productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")));
        Map<UUID, Location> racks = new HashMap<>();
        for (Map.Entry<UUID, UUID> e : rackByProduct.entrySet()) {
            Location rack = locationRepository.findByIdAndDeletedAtIsNull(e.getValue())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Location not found"));
            if (!rack.getWarehouse().getId().equals(transfer.getToWarehouse().getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Location is not in the destination warehouse");
            }
            racks.put(e.getKey(), rack);
        }

        List<StockMovement> in = new ArrayList<>();
        for (StockMovement shippedPart : out) {
            StockEntry source = shippedPart.getStockEntry();
            // The new batch keeps the age of the batch it came from, so old goods stay first in the destination's FIFO order.
            StockEntry entry = stockEntryRepository.save(StockEntry.builder()
                    .product(source.getProduct()).location(racks.get(source.getProduct().getId()))
                    .quantityReceived(shippedPart.getQuantity()).quantityRemaining(shippedPart.getQuantity())
                    .receivedAt(source.getReceivedAt()).exciseYear(source.getExciseYear())
                    .reference(transfer.getNumber()).createdBy(user.getId()).build());
            in.add(stockMovementRepository.save(StockMovement.builder()
                    .stockEntry(entry).type(MovementType.TRANSFER_IN).quantity(shippedPart.getQuantity())
                    .transfer(transfer).reference(transfer.getNumber()).createdBy(user.getId()).build()));
        }
        transfer.setStatus(TransferStatus.RECEIVED);
        transfer.setReceivedAt(LocalDateTime.now(clock));
        transfer.setReceivedBy(user.getId());
        return TransferResponse.from(transfer, out, in);
    }

    @Override
    @Transactional(readOnly = true)
    public TransferResponse get(UUID id) {
        StockTransfer transfer = stockTransferRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transfer not found"));
        return TransferResponse.from(transfer, stockMovementRepository.findByTransfer(id, MovementType.TRANSFER_OUT),
                stockMovementRepository.findByTransfer(id, MovementType.TRANSFER_IN));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransferListItem> list(UUID warehouseId, TransferStatus status, LocalDate from, LocalDate to, Pageable pageable) {
        return stockTransferRepository.findAll(StockSpecifications.transfers(warehouseId, status, from, to), pageable)
                .map(TransferListItem::from);
    }
}
