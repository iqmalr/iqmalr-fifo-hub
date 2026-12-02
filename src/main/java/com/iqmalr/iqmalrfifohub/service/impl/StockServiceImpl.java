package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.constant.AdjustDirection;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.entity.Location;
import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.entity.StockEntry;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.model.request.AdjustRequest;
import com.iqmalr.iqmalrfifohub.model.request.StockInRequest;
import com.iqmalr.iqmalrfifohub.model.response.MovementResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockEntryResponse;
import com.iqmalr.iqmalrfifohub.model.response.StockSummaryResponse;
import com.iqmalr.iqmalrfifohub.repository.*;
import com.iqmalr.iqmalrfifohub.service.CurrentUser;
import com.iqmalr.iqmalrfifohub.service.StockQuantity;
import com.iqmalr.iqmalrfifohub.service.StockService;
import com.iqmalr.iqmalrfifohub.service.WarehouseAccess;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StockServiceImpl implements StockService {
    private final ProductRepository productRepository;
    private final LocationRepository locationRepository;
    private final StockEntryRepository stockEntryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final CurrentUser currentUser;
    private final WarehouseAccess warehouseAccess;
    private final EntityManager entityManager;
    private final Clock clock;

    @Override
    @Transactional
    public List<StockEntryResponse> stockIn(StockInRequest request) {
        UserAccount user = currentUser.get();
        UUID userId = user.getId();
        LocalDateTime now = LocalDateTime.now(clock);
        // Lock every product up front in a fixed order so concurrent requests cannot deadlock.
        Map<UUID, Product> products = new HashMap<>();
        request.items().stream().map(StockInRequest.Item::productId).distinct().sorted()
                .forEach(id -> products.put(id, lockProduct(id)));

        List<StockEntryResponse> result = new ArrayList<>();
        for (StockInRequest.Item item : request.items()) {
            LocalDateTime receivedAt = item.receivedAt() == null ? now : item.receivedAt();
            if (receivedAt.isAfter(now)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "receivedAt cannot be in the future");
            }
            Product product = products.get(item.productId());
            Location location = locationRepository.findByIdAndDeletedAtIsNull(item.locationId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Location not found"));
            // the rack decides the warehouse
            warehouseAccess.check(user, location.getWarehouse());
            int slop = StockQuantity.toSlop(item.quantity(), item.unit(), product);
            StockEntry entry = stockEntryRepository.save(StockEntry.builder()
                    .product(product).location(location)
                    .quantityReceived(slop).quantityRemaining(slop)
                    .receivedAt(receivedAt).exciseYear(item.exciseYear())
                    .reference(request.reference()).createdBy(userId).build());
            stockMovementRepository.save(StockMovement.builder()
                    .stockEntry(entry).type(MovementType.IN).quantity(slop)
                    .reference(request.reference()).createdBy(userId).build());
            result.add(StockEntryResponse.from(entry));
        }
        return result;
    }

    @Override
    @Transactional
    public StockEntryResponse adjust(AdjustRequest request) {
        UserAccount user = currentUser.get();
        UUID userId = user.getId();
        StockEntry entry = stockEntryRepository.findById(request.stockEntryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Stock batch not found"));
        warehouseAccess.check(user, entry.getLocation().getWarehouse());
        lockProduct(entry.getProduct().getId());
        // Remaining may have changed between the first read and getting the lock.
        entityManager.refresh(entry);

        int delta = request.direction() == AdjustDirection.INCREASE ? request.quantity() : -request.quantity();
        long next = (long) entry.getQuantityRemaining() + delta;
        if (next < 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Decrease exceeds remaining stock");
        }
        if (next > entry.getQuantityReceived()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Increase exceeds quantity received; record extra goods as new stock in");
        }
        entry.setQuantityRemaining((int) next);
        stockMovementRepository.save(StockMovement.builder()
                .stockEntry(entry).type(MovementType.ADJUST).direction(request.direction())
                .quantity(request.quantity()).reason(request.reason()).createdBy(userId).build());
        return StockEntryResponse.from(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockSummaryResponse> summary(UUID productId, UUID locationId, UUID warehouseId) {
        // shortcut: aggregates in memory over open batches; move to a GROUP BY query if open batches reach the tens of thousands.
        Map<UUID, Product> products = new HashMap<>();
        Map<UUID, Map<UUID, StockSummaryResponse.WarehouseStock>> onRacks = new HashMap<>();
        for (StockEntry e : stockEntryRepository.findAll(StockSpecifications.batches(productId, locationId, warehouseId), Sort.unsorted())) {
            Product p = e.getProduct();
            Warehouse w = e.getLocation().getWarehouse();
            products.putIfAbsent(p.getId(), p);
            onRacks.computeIfAbsent(p.getId(), k -> new HashMap<>()).merge(w.getId(),
                    new StockSummaryResponse.WarehouseStock(w.getId(), w.getCode(), e.getQuantityRemaining()),
                    (a, b) -> new StockSummaryResponse.WarehouseStock(a.warehouseId(), a.warehouseCode(), a.slop() + b.slop()));
        }
        Map<UUID, Long> inTransit = new HashMap<>();
        for (Object[] row : stockMovementRepository.sumInTransitByProduct()) {
            inTransit.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        if (locationId == null && warehouseId == null) {
            // A product whose whole stock is on the road has no open batch, but the company still owns it.
            List<UUID> onlyInTransit = inTransit.keySet().stream()
                    .filter(id -> !products.containsKey(id) && (productId == null || productId.equals(id))).toList();
            productRepository.findAllById(onlyInTransit).forEach(p -> products.put(p.getId(), p));
        }
        return products.values().stream().sorted(Comparator.comparing(Product::getSku)).map(p -> {
            List<StockSummaryResponse.WarehouseStock> warehouses = onRacks.getOrDefault(p.getId(), Map.of()).values().stream()
                    .sorted(Comparator.comparing(StockSummaryResponse.WarehouseStock::warehouseCode)).toList();
            long total = warehouses.stream().mapToLong(StockSummaryResponse.WarehouseStock::slop).sum();
            return new StockSummaryResponse(p.getId(), p.getSku(), p.getName(), total,
                    total / p.getSlopPerCarton(), total % p.getSlopPerCarton(), inTransit.getOrDefault(p.getId(), 0L), warehouses);
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockEntryResponse> batches(UUID productId, UUID locationId, UUID warehouseId) {
        return stockEntryRepository.findAll(StockSpecifications.batches(productId, locationId, warehouseId),
                        Sort.by("product.sku", "receivedAt", "createdAt"))
                .stream().map(StockEntryResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MovementResponse> movements(UUID productId, UUID locationId, UUID warehouseId, MovementType type,
                                            LocalDate from, LocalDate to, Pageable pageable) {
        return stockMovementRepository.findAll(StockSpecifications.movements(productId, locationId, warehouseId, type, from, to), pageable)
                .map(MovementResponse::from);
    }

    private Product lockProduct(UUID id) {
        return productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }
}
