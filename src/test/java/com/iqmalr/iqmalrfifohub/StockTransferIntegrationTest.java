package com.iqmalr.iqmalrfifohub;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.*;

// PRD M6 (docs/prd/M5-multi-gudang.md): two-step transfer between warehouses.
class StockTransferIntegrationTest extends AbstractIntegrationTest {

    private LocalDateTime daysAgo(int d) {
        return LocalDateTime.now(ZONE).minusDays(d);
    }

    private String id(MvcResult r) throws Exception {
        assertEquals(201, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        return body(r).at("/data/id").asText();
    }

    @Test
    void shipThenReceive_keepsBatchAge_andStockOnTheRoadCannotBeSold() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String rackA1 = createLocation(admin, a[0]), rackA2 = createLocation(admin, a[0]);
        String rackB1 = createLocation(admin, b[0]), rackB2 = createLocation(admin, b[0]);
        call("POST", "/api/v1/stock/in", admin, Map.of("items", List.of(Map.of("productId", p, "locationId", rackA1,
                "quantity", 6, "unit", "SLOP", "receivedAt", daysAgo(10).toString(), "exciseYear", 2025))));
        stockIn(admin, p, rackA2, 10, "SLOP", daysAgo(5));
        stockIn(admin, p, rackB1, 10, "SLOP", daysAgo(2)); // local stock of B, the youngest
        int total = remaining(p);

        // --- ship 10 out of A: 6 from the oldest batch, 4 from the next
        MvcResult shipped = ship(admin, a[0], b[0], p, 10, "SLOP");
        String transfer = id(shipped);
        JsonNode data = body(shipped).get("data");
        assertEquals("SHIPPED", data.get("status").asText());
        assertTrue(data.get("number").asText().matches("TR/" + a[1] + "/\\d{4}/\\d{2}/0001"), data.get("number").asText());
        assertEquals(6, data.at("/items/0/picks/0/slop").asInt());
        assertEquals(4, data.at("/items/0/picks/1/slop").asInt());
        assertEquals(0, data.get("received").size());

        // --- on the road: gone from A, not yet in B, not sellable anywhere
        assertEquals(6, remainingIn(p, a[0]));
        assertEquals(10, remainingIn(p, b[0]));
        assertEquals(10, inTransit(p));
        assertEquals(total, remaining(p) + inTransit(p), "nothing is lost while on the road");
        MvcResult tooEarly = deliveryFrom(admin, b[0], c, p, 15, "SLOP");
        assertEquals(422, tooEarly.getResponse().getStatus());
        assertEquals(10, body(tooEarly).at("/data/0/availableSlop").asInt());
        JsonNode summary = body(call("GET", "/api/v1/stock?productId=" + p, admin, null)).at("/data/0");
        assertEquals(16, summary.get("totalSlop").asInt());
        assertEquals(10, summary.get("inTransitSlop").asInt());
        assertEquals(1, body(call("GET", "/api/v1/stock/transfers?status=SHIPPED&warehouseId=" + b[0], admin, null)).get("data").size());
        assertEquals(409, status("DELETE", "/api/v1/warehouses/" + b[0], admin, null));
        assertInvariant(p);

        // --- receive in B
        MvcResult received = receive(admin, transfer, p, rackB2);
        assertEquals(200, received.getResponse().getStatus(), received.getResponse().getContentAsString());
        assertEquals("RECEIVED", body(received).at("/data/status").asText());
        assertEquals(10, body(received).at("/data/received/0/totalSlop").asInt());
        assertEquals(20, remainingIn(p, b[0]));
        assertEquals(0, inTransit(p));
        assertEquals(total, remaining(p));
        // each new batch in B carries the receivedAt and excise year of the batch it came from
        Integer aged = jdbc.queryForObject("""
                SELECT COUNT(*) FROM t_stock_movement i JOIN t_stock_entry dest ON dest.id = i.stock_entry_id
                JOIN t_stock_movement o ON o.transfer_id = i.transfer_id AND o.type = 'TRANSFER_OUT' AND o.quantity = i.quantity
                JOIN t_stock_entry src ON src.id = o.stock_entry_id
                WHERE i.transfer_id = ?::uuid AND i.type = 'TRANSFER_IN' AND dest.received_at = src.received_at
                  AND dest.excise_year IS NOT DISTINCT FROM src.excise_year AND dest.quantity_received = i.quantity""", Integer.class, transfer);
        assertEquals(2, aged);
        assertEquals(409, receive(admin, transfer, p, rackB2).getResponse().getStatus(), "a transfer is received once");
        assertEquals(20, remainingIn(p, b[0]));

        // --- B now ships the transferred goods first: they are older than its local batch
        MvcResult note = deliveryFrom(admin, b[0], c, p, 12, "SLOP");
        assertEquals(201, note.getResponse().getStatus());
        JsonNode picks = body(note).at("/data/items/0/picks");
        assertEquals(3, picks.size());
        assertEquals(6, picks.get(0).get("slop").asInt());
        assertEquals(2025, picks.get(0).get("exciseYear").asInt());
        assertEquals(4, picks.get(1).get("slop").asInt());
        assertEquals(2, picks.get(2).get("slop").asInt(), "the local batch goes last");
        assertEquals(total - 12, remaining(p));
        assertInvariant(p);

        JsonNode detail = body(call("GET", "/api/v1/stock/transfers/" + transfer, admin, null)).get("data");
        assertEquals(b[1], detail.get("toWarehouseCode").asText());
        assertEquals(10, detail.at("/items/0/totalSlop").asInt());
        assertEquals(10, detail.at("/received/0/totalSlop").asInt());
        assertEquals(0, body(call("GET", "/api/v1/stock/transfers?status=SHIPPED&warehouseId=" + b[0], admin, null)).get("data").size());
        JsonNode moves = body(call("GET", "/api/v1/stock/movements?productId=" + p + "&type=TRANSFER_OUT", admin, null)).get("data");
        assertEquals(2, moves.size());
        assertEquals(detail.get("number").asText(), moves.get(0).get("transferNumber").asText());
    }

    @Test
    void wholeStockOnTheRoadStillShowsInSummary_andBlocksDeletingTheProduct() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20);
        stockIn(admin, p, createLocation(admin, a[0]), 7, "SLOP", null);
        String transfer = id(ship(admin, a[0], b[0], p, 7, "SLOP"));

        JsonNode summary = body(call("GET", "/api/v1/stock?productId=" + p, admin, null)).get("data");
        assertEquals(1, summary.size(), "no open batch anywhere, but the company still owns 7 slop");
        assertEquals(0, summary.get(0).get("totalSlop").asInt());
        assertEquals(7, summary.get(0).get("inTransitSlop").asInt());
        assertEquals(0, body(call("GET", "/api/v1/stock?productId=" + p + "&warehouseId=" + a[0], admin, null)).get("data").size());
        assertEquals(409, status("DELETE", "/api/v1/products/" + p, admin, null));

        assertEquals(200, receive(admin, transfer, p, createLocation(admin, b[0])).getResponse().getStatus());
        assertEquals(7, remainingIn(p, b[0]));
    }

    @Test
    void shipAndReceiveValidation_changeNothingOnError() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20), q = createProduct(admin, 20);
        String rackA = createLocation(admin, a[0]), rackB = createLocation(admin, b[0]);
        stockIn(admin, p, rackA, 10, "SLOP", null);
        stockIn(admin, q, rackA, 10, "SLOP", null);

        assertEquals(400, ship(admin, a[0], a[0], p, 1, "SLOP").getResponse().getStatus(), "same warehouse");
        assertEquals(400, ship(admin, a[0], b[0], p, 1, "SLOP", p, 2, "SLOP").getResponse().getStatus(), "duplicate product");
        assertEquals(404, ship(admin, a[0], UUID.randomUUID().toString(), p, 1, "SLOP").getResponse().getStatus());
        MvcResult shortage = ship(admin, a[0], b[0], p, 5, "SLOP", q, 11, "SLOP");
        assertEquals(422, shortage.getResponse().getStatus());
        assertEquals(q, body(shortage).at("/data/0/productId").asText());
        assertEquals(10, remainingIn(p, a[0]), "one short product cancels the whole transfer");
        assertEquals(0, inTransit(p));

        // the failed attempts did not use up a number
        MvcResult ok = ship(admin, a[0], b[0], p, 5, "SLOP", q, 4, "SLOP");
        String transfer = id(ok);
        assertTrue(body(ok).at("/data/number").asText().endsWith("/0001"));
        assertTrue(body(ship(admin, a[0], b[0], p, 1, "SLOP")).at("/data/number").asText().endsWith("/0002"));

        assertEquals(400, receive(admin, transfer, p, rackB).getResponse().getStatus(), "partial receipt is not supported");
        assertEquals(400, receive(admin, transfer, p, rackB, q, rackB, createProduct(admin, 20), rackB).getResponse().getStatus(), "product not in shipment");
        assertEquals(400, receive(admin, transfer, p, rackB, q, rackA).getResponse().getStatus(), "rack of another warehouse");
        assertEquals(404, receive(admin, transfer, p, rackB, q, UUID.randomUUID().toString()).getResponse().getStatus());
        assertEquals(404, receive(admin, UUID.randomUUID().toString(), p, rackB).getResponse().getStatus());
        assertEquals(404, status("GET", "/api/v1/stock/transfers/" + UUID.randomUUID(), admin, null));
        assertEquals("SHIPPED", body(call("GET", "/api/v1/stock/transfers/" + transfer, admin, null)).at("/data/status").asText());
        assertEquals(0, remainingIn(p, b[0]));
        assertEquals(0, remainingIn(q, b[0]));

        assertEquals(200, receive(admin, transfer, q, rackB, p, rackB).getResponse().getStatus());
        assertEquals(5, remainingIn(p, b[0]));
        assertEquals(4, remainingIn(q, b[0]));
        assertInvariant(p);
        assertInvariant(q);
    }

    @Test
    void twoPeopleReceivingTheSameTransferCreateItsBatchesOnce() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20);
        String rackB = createLocation(admin, b[0]);
        stockIn(admin, p, createLocation(admin, a[0]), 4, "SLOP", daysAgo(3));
        stockIn(admin, p, createLocation(admin, a[0]), 4, "SLOP", daysAgo(2));
        String transfer = id(ship(admin, a[0], b[0], p, 8, "SLOP"));

        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> receive(admin, transfer, p, rackB).getResponse().getStatus());
        }
        List<Integer> statuses = MultiWarehouseIntegrationTest.inParallel(calls);
        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), statuses.toString());
        assertEquals(7, statuses.stream().filter(s -> s == 409).count(), statuses.toString());
        assertEquals(8, remainingIn(p, b[0]));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM t_stock_movement WHERE transfer_id = ?::uuid AND type = 'TRANSFER_IN'", Integer.class, transfer));
        assertInvariant(p);
    }

    @Test
    void parallelTransfersAndDeliveriesOnOneProductNeverOversell() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20), other = createProduct(admin, 20), c = createCustomer(admin);
        String rackA = createLocation(admin, a[0]);
        stockIn(admin, p, rackA, 20, "SLOP", daysAgo(1));
        stockIn(admin, other, rackA, 100, "SLOP", daysAgo(1));

        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            // opposite item order in the two kinds of request must not deadlock
            calls.add(() -> ship(admin, a[0], b[0], p, 3, "SLOP", other, 1, "SLOP").getResponse().getStatus());
            calls.add(() -> deliveryFrom(admin, a[0], c, other, 1, "SLOP", p, 3, "SLOP").getResponse().getStatus());
        }
        List<Integer> statuses = MultiWarehouseIntegrationTest.inParallel(calls);
        assertTrue(statuses.stream().allMatch(s -> s == 201 || s == 422), "no deadlock, no 500: " + statuses);
        long ok = statuses.stream().filter(s -> s == 201).count();
        assertEquals(6, ok, "20 slop / 3 per request");
        assertEquals(2, remainingIn(p, a[0]));
        int sold = jdbc.queryForObject("""
                SELECT COALESCE(SUM(m.quantity),0) FROM t_stock_movement m JOIN t_stock_entry e ON e.id = m.stock_entry_id
                WHERE e.product_id = ?::uuid AND m.type = 'OUT'""", Integer.class, p);
        assertEquals(20, remaining(p) + inTransit(p) + sold, "sold + on the road + on racks = what came in");
        assertInvariant(p);
        assertInvariant(other);
    }

    @Test
    void permissions() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String staff = tokenFor("ROLE_STAFF", a[0], b[0]), manager = tokenFor("ROLE_MANAGER");
        String warehouseAdmin = tokenFor("ROLE_WAREHOUSE_ADMIN", a[0], b[0]);
        String p = createProduct(admin, 20);
        String rackB = createLocation(admin, b[0]);
        stockIn(admin, p, createLocation(admin, a[0]), 10, "SLOP", null);

        assertEquals(403, ship(staff, a[0], b[0], p, 1, "SLOP").getResponse().getStatus());
        assertEquals(403, ship(manager, a[0], b[0], p, 1, "SLOP").getResponse().getStatus());
        String transfer = id(ship(warehouseAdmin, a[0], b[0], p, 1, "SLOP"));
        assertEquals(403, receive(manager, transfer, p, rackB).getResponse().getStatus());
        assertEquals(200, status("GET", "/api/v1/stock/transfers/" + transfer, manager, null));
        assertEquals(200, status("GET", "/api/v1/stock/transfers", staff, null));
        assertEquals(200, receive(staff, transfer, p, rackB).getResponse().getStatus());
        assertEquals(400, status("POST", "/api/v1/stock/transfers", admin, Map.of("fromWarehouseId", a[0], "items", List.of())));
    }
}
