package com.iqmalr.iqmalrfifohub.service.impl;

import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.entity.StockEntry;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.exception.InsufficientStockException;
import com.iqmalr.iqmalrfifohub.model.request.DeliveryNoteRequest;
import com.iqmalr.iqmalrfifohub.model.response.ShortageResponse;
import com.iqmalr.iqmalrfifohub.repository.ProductRepository;
import com.iqmalr.iqmalrfifohub.repository.StockEntryRepository;
import com.iqmalr.iqmalrfifohub.service.StockQuantity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Takes stock out of one warehouse, oldest batch first. Shared by delivery notes and transfers so both
// queue on the same per-product mutex and follow the same FIFO order.
@Component
@RequiredArgsConstructor
public class FifoAllocator {
    private final ProductRepository productRepository;
    private final StockEntryRepository stockEntryRepository;

    /** One batch and how many slop were taken from it. */
    public record Take(StockEntry entry, int quantity) {
    }

    /**
     * All or nothing: when any product is short, nothing changes and InsufficientStockException lists every shortage.
     * Must run inside the caller's transaction, because the product row locks are held until it commits.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Take> take(Warehouse warehouse, List<DeliveryNoteRequest.Item> items) {
        Set<UUID> distinct = new HashSet<>();
        for (DeliveryNoteRequest.Item item : items) {
            if (!distinct.add(item.productId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate product in items");
            }
        }
        // 1. Lock each product row (the per-product mutex) in a fixed order, so two requests with the same
        //    products in opposite order cannot deadlock.
        List<DeliveryNoteRequest.Item> sorted = items.stream()
                .sorted(Comparator.comparing(DeliveryNoteRequest.Item::productId)).toList();
        Map<UUID, Product> products = new LinkedHashMap<>();
        for (DeliveryNoteRequest.Item item : sorted) {
            products.put(item.productId(), productRepository.findByIdForUpdate(item.productId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")));
        }
        // 2. With the locks held, read this warehouse's batches oldest first and check every product before touching anything.
        Map<UUID, Integer> needed = new LinkedHashMap<>();
        Map<UUID, List<StockEntry>> batches = new LinkedHashMap<>();
        List<ShortageResponse> shortages = new ArrayList<>();
        for (DeliveryNoteRequest.Item item : sorted) {
            Product product = products.get(item.productId());
            int need = StockQuantity.toSlop(item.quantity(), item.unit(), product);
            List<StockEntry> list = stockEntryRepository.findFifo(product.getId(), warehouse.getId());
            long available = list.stream().mapToLong(StockEntry::getQuantityRemaining).sum();
            if (available < need) {
                // tells the user whether a transfer or shipping from another warehouse would solve it
                long elsewhere = stockEntryRepository.sumRemaining(product.getId()) - available;
                shortages.add(new ShortageResponse(product.getId(), product.getSku(), product.getName(), need, (int) available, elsewhere));
            }
            needed.put(product.getId(), need);
            batches.put(product.getId(), list);
        }
        if (!shortages.isEmpty()) {
            throw new InsufficientStockException(shortages);
        }
        // 3. Take from the oldest batch, then the next one.
        List<Take> takes = new ArrayList<>();
        for (Map.Entry<UUID, Integer> need : needed.entrySet()) {
            int left = need.getValue();
            for (StockEntry entry : batches.get(need.getKey())) {
                if (left == 0) {
                    break;
                }
                int take = Math.min(entry.getQuantityRemaining(), left);
                entry.setQuantityRemaining(entry.getQuantityRemaining() - take);
                left -= take;
                takes.add(new Take(entry, take));
            }
        }
        return takes;
    }
}
