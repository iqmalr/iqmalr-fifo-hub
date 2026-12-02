package com.iqmalr.iqmalrfifohub.model.response;

import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DeliveryNoteResponse(
        UUID id, String number, UUID customerId, String customerCode, String customerName,
        LocalDateTime issuedAt, String note, List<Item> items, UUID warehouseId, String warehouseCode) {
    public record Item(UUID productId, String sku, String name, int totalSlop, int cartons, int slopRest, List<Pick> picks) {
    }

    /** One pick instruction: take this many slop from this rack (oldest batch first). */
    public record Pick(String locationCode, int slop, int cartons, int slopRest, LocalDateTime receivedAt, Integer exciseYear) {
    }

    /** Groups movements per product, keeping their order as the pick order. Also used for transfers. */
    public static List<Item> itemsFrom(List<StockMovement> movements) {
        Map<UUID, List<StockMovement>> byProduct = new LinkedHashMap<>();
        for (StockMovement m : movements) {
            byProduct.computeIfAbsent(m.getStockEntry().getProduct().getId(), k -> new ArrayList<>()).add(m);
        }
        List<Item> items = new ArrayList<>();
        for (List<StockMovement> list : byProduct.values()) {
            Product p = list.get(0).getStockEntry().getProduct();
            int per = p.getSlopPerCarton();
            List<Pick> picks = list.stream().map(m -> new Pick(
                    m.getStockEntry().getLocation().getCode(), m.getQuantity(), m.getQuantity() / per, m.getQuantity() % per,
                    m.getStockEntry().getReceivedAt(), m.getStockEntry().getExciseYear())).toList();
            int total = list.stream().mapToInt(StockMovement::getQuantity).sum();
            items.add(new Item(p.getId(), p.getSku(), p.getName(), total, total / per, total % per, picks));
        }
        items.sort(Comparator.comparing(Item::name).thenComparing(Item::productId));
        return items;
    }
}
