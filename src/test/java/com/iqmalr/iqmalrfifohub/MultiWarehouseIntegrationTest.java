package com.iqmalr.iqmalrfifohub;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

// PRD M5 (docs/prd/M5-multi-gudang.md): warehouses, racks per warehouse, FIFO and delivery notes per warehouse.
class MultiWarehouseIntegrationTest extends AbstractIntegrationTest {

    private LocalDateTime daysAgo(int d) {
        return LocalDateTime.now(ZONE).minusDays(d);
    }

    /** Runs all calls at the same moment and returns their HTTP statuses. */
    static List<Integer> inParallel(List<Callable<Integer>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> c : calls) {
            futures.add(pool.submit(() -> {
                start.await();
                return c.call();
            }));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) {
            statuses.add(f.get(120, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return statuses;
    }

    @Test
    void withOneWarehouseOldRequestsStillWork_withSeveralWarehouseIdIsRequired() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin);
        Map<String, Object> rack = Map.of("code", "Q-%02d-01-1".formatted(System.nanoTime() % 100), "description", "tanpa warehouseId");
        Map<String, Object> note = Map.of("customerId", c, "items", List.of(Map.of("productId", p, "quantity", 1, "unit", "SLOP")));

        // Other tests left their warehouses in the shared database: hide them to get a single-warehouse installation.
        List<String> others = jdbc.queryForList("SELECT id::text FROM m_warehouse WHERE code <> 'GDG-01' AND deleted_at IS NULL", String.class);
        jdbc.update("UPDATE m_warehouse SET deleted_at = now() WHERE code <> 'GDG-01' AND deleted_at IS NULL");
        try {
            MvcResult created = call("POST", "/api/v1/locations", admin, rack);
            assertEquals(201, created.getResponse().getStatus(), created.getResponse().getContentAsString());
            assertEquals("GDG-01", body(created).at("/data/warehouseCode").asText());
            String loc = body(created).at("/data/id").asText();
            assertEquals(201, stockIn(admin, p, loc, 10, "SLOP", null).getResponse().getStatus());

            MvcResult delivered = call("POST", "/api/v1/delivery-notes", admin, note);
            assertEquals(201, delivered.getResponse().getStatus(), delivered.getResponse().getContentAsString());
            assertEquals("GDG-01", body(delivered).at("/data/warehouseCode").asText());
            assertTrue(body(delivered).at("/data/number").asText().matches("SJ/GDG-01/\\d{4}/\\d{2}/\\d{4}"));

            // A new operator can work at once, like before warehouses existed.
            String username = unique("staff");
            MvcResult user = call("POST", "/api/v1/users", admin, Map.of("username", username, "password", "password123", "role", "ROLE_STAFF"));
            assertEquals(1, body(user).at("/data/warehouseIds").size());
            assertEquals(201, stockIn(login(username, "password123"), p, loc, 1, "SLOP", null).getResponse().getStatus());
        } finally {
            for (String id : others) {
                jdbc.update("UPDATE m_warehouse SET deleted_at = NULL WHERE id = ?::uuid", id);
            }
        }

        createWarehouse(admin);
        MvcResult rejected = call("POST", "/api/v1/delivery-notes", admin, note);
        assertEquals(400, rejected.getResponse().getStatus());
        assertTrue(body(rejected).get("message").asText().contains("warehouseId"));
        assertEquals(400, status("POST", "/api/v1/locations", admin, Map.of("code", "Q-99-01-1")));
        assertEquals(404, status("POST", "/api/v1/delivery-notes", admin, Map.of("customerId", c, "warehouseId", java.util.UUID.randomUUID(),
                "items", List.of(Map.of("productId", p, "quantity", 1, "unit", "SLOP")))));
        // With several warehouses a new operator starts without any, until the super admin assigns one.
        MvcResult user = call("POST", "/api/v1/users", admin, Map.of("username", unique("staff"), "password", "password123", "role", "ROLE_STAFF"));
        assertEquals(0, body(user).at("/data/warehouseIds").size());
    }

    @Test
    void deliveryTakesOnlyFromItsOwnWarehouse_evenWhenAnotherHoldsOlderStock() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String rackA = createLocation(admin, a[0]), rackB = createLocation(admin, b[0]);
        stockIn(admin, p, rackB, 20, "SLOP", daysAgo(10)); // the oldest batch of the company, but in B
        stockIn(admin, p, rackA, 10, "SLOP", daysAgo(1));

        MvcResult r = deliveryFrom(admin, a[0], c, p, 5, "SLOP");
        assertEquals(201, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        JsonNode picks = body(r).at("/data/items/0/picks");
        assertEquals(1, picks.size());
        assertEquals(5, picks.get(0).get("slop").asInt());
        assertEquals(a[1], body(r).at("/data/warehouseCode").asText());
        assertEquals(5, remainingIn(p, a[0]));
        assertEquals(20, remainingIn(p, b[0]), "warehouse B is untouched");

        // A is short although the company as a whole has enough: nothing changes, and the answer says where the rest is.
        MvcResult shortage = deliveryFrom(admin, a[0], c, p, 8, "SLOP");
        assertEquals(422, shortage.getResponse().getStatus());
        assertEquals(5, body(shortage).at("/data/0/availableSlop").asInt());
        assertEquals(20, body(shortage).at("/data/0/availableElsewhereSlop").asInt());
        assertEquals(5, remainingIn(p, a[0]));
        assertEquals(20, remainingIn(p, b[0]));
        assertInvariant(p);

        // Reads: total with a split per warehouse, or one warehouse only.
        JsonNode all = body(call("GET", "/api/v1/stock?productId=" + p, admin, null)).at("/data/0");
        assertEquals(25, all.get("totalSlop").asInt());
        assertEquals(2, all.get("warehouses").size());
        int sum = all.get("warehouses").get(0).get("slop").asInt() + all.get("warehouses").get(1).get("slop").asInt();
        assertEquals(remaining(p), sum, "per-warehouse stock adds up to the product total");
        JsonNode onlyA = body(call("GET", "/api/v1/stock?productId=" + p + "&warehouseId=" + a[0], admin, null)).get("data");
        assertEquals(5, onlyA.get(0).get("totalSlop").asInt());
        assertEquals(remainingIn(p, a[0]), onlyA.get(0).get("totalSlop").asInt());

        JsonNode batchesB = body(call("GET", "/api/v1/stock/batches?productId=" + p + "&warehouseId=" + b[0], admin, null)).get("data");
        assertEquals(1, batchesB.size());
        assertEquals(b[1], batchesB.get(0).get("warehouseCode").asText());
        JsonNode movesA = body(call("GET", "/api/v1/stock/movements?productId=" + p + "&warehouseId=" + a[0], admin, null)).get("data");
        assertEquals(2, movesA.size(), "IN and OUT in warehouse A");
        JsonNode notesA = body(call("GET", "/api/v1/delivery-notes?warehouseId=" + a[0], admin, null)).get("data");
        assertEquals(1, notesA.size());
        assertEquals(a[1], notesA.get(0).get("warehouseCode").asText());
        assertEquals(0, body(call("GET", "/api/v1/delivery-notes?warehouseId=" + b[0], admin, null)).get("data").size());
    }

    @Test
    void twentyParallelDeliveriesOverTwoWarehousesNeverOversellEitherOne() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20), c = createCustomer(admin);
        stockIn(admin, p, createLocation(admin, a[0]), 30, "SLOP", daysAgo(2));
        stockIn(admin, p, createLocation(admin, b[0]), 50, "SLOP", daysAgo(1));

        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String warehouse = i % 2 == 0 ? a[0] : b[0];
            calls.add(() -> deliveryFrom(admin, warehouse, c, p, 10, "SLOP").getResponse().getStatus());
        }
        List<Integer> statuses = inParallel(calls);
        assertTrue(statuses.stream().allMatch(s -> s == 201 || s == 422), "no deadlock, no 500: " + statuses);
        // 10 requests of 10 slop per warehouse: A can serve 3, B can serve 5
        assertEquals(8, statuses.stream().filter(s -> s == 201).count());
        assertEquals(0, remainingIn(p, a[0]));
        assertEquals(0, remainingIn(p, b[0]));
        assertInvariant(p);
    }

    @Test
    void numbersRunPerWarehouse_andDoNotSkipAfterAFailedNote() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String p = createProduct(admin, 20), c = createCustomer(admin);
        stockIn(admin, p, createLocation(admin, a[0]), 10, "SLOP", null);
        stockIn(admin, p, createLocation(admin, b[0]), 10, "SLOP", null);
        String month = "%d/%02d".formatted(LocalDateTime.now(ZONE).getYear(), LocalDateTime.now(ZONE).getMonthValue());

        assertEquals("SJ/" + a[1] + "/" + month + "/0001", body(deliveryFrom(admin, a[0], c, p, 1, "SLOP")).at("/data/number").asText());
        assertEquals("SJ/" + b[1] + "/" + month + "/0001", body(deliveryFrom(admin, b[0], c, p, 1, "SLOP")).at("/data/number").asText());
        assertEquals(422, deliveryFrom(admin, a[0], c, p, 999, "SLOP").getResponse().getStatus());
        assertEquals("SJ/" + a[1] + "/" + month + "/0002", body(deliveryFrom(admin, a[0], c, p, 1, "SLOP")).at("/data/number").asText());
        assertEquals("SJ/" + b[1] + "/" + month + "/0002", body(deliveryFrom(admin, b[0], c, p, 1, "SLOP")).at("/data/number").asText());
    }

    @Test
    void rackCodesAreUniquePerWarehouse_andARackNeverChangesWarehouse() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String code = "K-01-01-1";
        MvcResult inA = call("POST", "/api/v1/locations", admin, Map.of("code", code, "warehouseId", a[0]));
        assertEquals(201, inA.getResponse().getStatus());
        assertEquals(201, status("POST", "/api/v1/locations", admin, Map.of("code", code, "warehouseId", b[0])), "same code in another warehouse");
        assertEquals(409, status("POST", "/api/v1/locations", admin, Map.of("code", code, "warehouseId", a[0])), "same code in the same warehouse");

        String rack = body(inA).at("/data/id").asText();
        assertEquals(400, status("PUT", "/api/v1/locations/" + rack, admin, Map.of("code", code, "warehouseId", b[0])));
        assertEquals(200, status("PUT", "/api/v1/locations/" + rack, admin, Map.of("code", "K-01-01-2", "warehouseId", a[0])));
        assertEquals(200, status("PUT", "/api/v1/locations/" + rack, admin, Map.of("code", "K-01-01-3")));
        assertEquals(a[1], body(call("GET", "/api/v1/locations/" + rack, admin, null)).at("/data/warehouseCode").asText());

        JsonNode listed = body(call("GET", "/api/v1/locations?warehouseId=" + a[0], admin, null)).get("data");
        assertEquals(1, listed.size());
        // a deleted rack keeps its code inside its warehouse
        assertEquals(200, status("DELETE", "/api/v1/locations/" + rack, admin, null));
        assertEquals(409, status("POST", "/api/v1/locations", admin, Map.of("code", "K-01-01-3", "warehouseId", a[0])));
    }

    @Test
    void warehouseCrudRulesAndPermissions() throws Exception {
        String admin = adminToken();
        String warehouseAdmin = tokenFor("ROLE_WAREHOUSE_ADMIN"), staff = tokenFor("ROLE_STAFF"), manager = tokenFor("ROLE_MANAGER");
        String[] w = createWarehouse(admin);
        Map<String, Object> req = Map.of("code", w[1], "name", "Gudang Kota B", "address", "Jl. Baru 1");

        for (String token : List.of(warehouseAdmin, staff, manager)) {
            assertEquals(403, status("POST", "/api/v1/warehouses", token, Map.of("code", "X" + System.nanoTime() % 100000, "name", "n")));
            assertEquals(403, status("PUT", "/api/v1/warehouses/" + w[0], token, req));
            assertEquals(403, status("DELETE", "/api/v1/warehouses/" + w[0], token, null));
            assertEquals(200, status("GET", "/api/v1/warehouses/" + w[0], token, null));
            assertEquals(200, status("GET", "/api/v1/warehouses", token, null));
        }
        assertEquals(409, status("POST", "/api/v1/warehouses", admin, req), "duplicate code");
        assertEquals(400, status("POST", "/api/v1/warehouses", admin, Map.of("code", "gdg 02", "name", "n")), "code goes into document numbers");
        assertEquals(400, status("POST", "/api/v1/warehouses", admin, Map.of("code", "GDG-99")), "name is required");

        MvcResult updated = call("PUT", "/api/v1/warehouses/" + w[0], admin, req);
        assertEquals(200, updated.getResponse().getStatus());
        assertEquals("Gudang Kota B", body(updated).at("/data/name").asText());
        assertEquals(400, status("PUT", "/api/v1/warehouses/" + w[0], admin, Map.of("code", w[1] + "X", "name", "n")), "code cannot change");
        JsonNode found = body(call("GET", "/api/v1/warehouses?q=" + w[1].toLowerCase(), admin, null)).get("data");
        assertEquals(1, found.size());

        String rack = createLocation(admin, w[0]);
        assertEquals(409, status("DELETE", "/api/v1/warehouses/" + w[0], admin, null), "still has racks");
        assertEquals(200, status("DELETE", "/api/v1/locations/" + rack, admin, null));
        assertEquals(200, status("DELETE", "/api/v1/warehouses/" + w[0], admin, null));
        assertEquals(404, status("GET", "/api/v1/warehouses/" + w[0], admin, null));
        assertEquals(409, status("POST", "/api/v1/warehouses", admin, req), "a deleted warehouse keeps its code");
        assertEquals(404, status("POST", "/api/v1/locations", admin, Map.of("code", "K-02-01-1", "warehouseId", w[0])));
    }
}
