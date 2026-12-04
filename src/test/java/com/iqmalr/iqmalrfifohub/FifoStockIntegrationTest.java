package com.iqmalr.iqmalrfifohub;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class FifoStockIntegrationTest extends AbstractIntegrationTest {

    private LocalDateTime daysAgo(int d) {
        return LocalDateTime.now(ZONE).minusDays(d);
    }

    @Test
    void takesFromOneBatch_exactFinish_andAcrossThreeBatches() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String r1 = createLocation(admin), r2 = createLocation(admin), r3 = createLocation(admin);
        stockIn(admin, p, r1, 10, "SLOP", daysAgo(3));
        stockIn(admin, p, r2, 10, "SLOP", daysAgo(2));
        stockIn(admin, p, r3, 10, "SLOP", daysAgo(1));

        MvcResult one = delivery(admin, c, p, 4, "SLOP");
        assertEquals(201, one.getResponse().getStatus());
        assertEquals(1, body(one).at("/data/items/0/picks").size());
        assertEquals(26, remaining(p));

        // 6 left in batch 1 -> exactly empties it
        MvcResult exact = delivery(admin, c, p, 6, "SLOP");
        assertEquals(201, exact.getResponse().getStatus());
        assertEquals(1, body(exact).at("/data/items/0/picks").size());
        assertEquals(20, remaining(p));

        // 25 = 10 + 10 + 5 across all remaining batches
        MvcResult three = delivery(admin, c, p, 25, "SLOP");
        assertEquals(422, three.getResponse().getStatus());
        MvcResult across = delivery(admin, c, p, 15, "SLOP");
        assertEquals(201, across.getResponse().getStatus());
        JsonNode picks = body(across).at("/data/items/0/picks");
        assertEquals(2, picks.size());
        assertEquals(10, picks.get(0).get("slop").asInt());
        assertEquals(5, picks.get(1).get("slop").asInt());
        assertEquals(5, remaining(p));
        assertInvariant(p);
    }

    @Test
    void olderReceivedAtGoesFirstEvenIfCreatedLater_andTiesFollowCreationOrder() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String newer = createLocation(admin), older = createLocation(admin);
        stockIn(admin, p, newer, 10, "SLOP", daysAgo(1));
        stockIn(admin, p, older, 10, "SLOP", daysAgo(5));
        JsonNode picks = body(delivery(admin, c, p, 12, "SLOP")).at("/data/items/0/picks");
        assertEquals(older, locationIdOf(picks.get(0).get("locationCode").asText()));
        assertEquals(10, picks.get(0).get("slop").asInt());

        // same receivedAt: the batch created first goes first
        String p2 = createProduct(admin, 20);
        String first = createLocation(admin), second = createLocation(admin);
        LocalDateTime same = daysAgo(2);
        stockIn(admin, p2, first, 5, "SLOP", same);
        stockIn(admin, p2, second, 5, "SLOP", same);
        JsonNode tie = body(delivery(admin, c, p2, 3, "SLOP")).at("/data/items/0/picks");
        assertEquals(first, locationIdOf(tie.get(0).get("locationCode").asText()));
    }

    private String locationIdOf(String code) {
        return jdbc.queryForObject("SELECT id::text FROM m_location WHERE code = ?", String.class, code);
    }

    @Test
    void shortageOnOneProductChangesNothing_and422NamesTheProduct() throws Exception {
        String admin = adminToken();
        String a = createProduct(admin, 20), b = createProduct(admin, 20), c = createCustomer(admin);
        String loc = createLocation(admin);
        stockIn(admin, a, loc, 50, "SLOP", daysAgo(1));
        stockIn(admin, b, loc, 5, "SLOP", daysAgo(1));
        int notesBefore = jdbc.queryForObject("SELECT COUNT(*) FROM t_delivery_note", Integer.class);
        int movesBefore = jdbc.queryForObject("SELECT COUNT(*) FROM t_stock_movement", Integer.class);

        MvcResult r = delivery(admin, c, a, 10, "SLOP", b, 6, "SLOP");
        assertEquals(422, r.getResponse().getStatus());
        JsonNode data = body(r).get("data");
        assertEquals(1, data.size());
        assertEquals(b, data.get(0).get("productId").asText());
        assertEquals(6, data.get(0).get("requestedSlop").asInt());
        assertEquals(5, data.get(0).get("availableSlop").asInt());

        assertEquals(50, remaining(a));
        assertEquals(5, remaining(b));
        assertEquals(notesBefore, (int) jdbc.queryForObject("SELECT COUNT(*) FROM t_delivery_note", Integer.class));
        assertEquals(movesBefore, (int) jdbc.queryForObject("SELECT COUNT(*) FROM t_stock_movement", Integer.class));
    }

    @Test
    void duplicateProductInOneNoteIsRejected() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin), loc = createLocation(admin);
        stockIn(admin, p, loc, 50, "SLOP", daysAgo(1));
        assertEquals(400, delivery(admin, c, p, 1, "SLOP", p, 2, "SLOP").getResponse().getStatus());
    }

    @Test
    void cartonToSlopConversion_mixedUnitsOnSameProduct() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin), loc = createLocation(admin);
        MvcResult in = stockIn(admin, p, loc, 2, "CARTON", daysAgo(1));
        assertEquals(40, body(in).at("/data/0/quantityReceived").asInt());

        MvcResult out = delivery(admin, c, p, 1, "CARTON");
        assertEquals(20, body(out).at("/data/items/0/totalSlop").asInt());
        assertEquals(1, body(out).at("/data/items/0/cartons").asInt());
        delivery(admin, c, p, 5, "SLOP");
        assertEquals(15, remaining(p));
        MvcResult summary = call("GET", "/api/v1/stock?productId=" + p, admin, null);
        assertEquals(15, body(summary).at("/data/0/totalSlop").asInt());
        assertEquals(0, body(summary).at("/data/0/cartons").asInt());
        assertEquals(15, body(summary).at("/data/0/slopRest").asInt());
        assertInvariant(p);
    }

    @Test
    void futureReceivedAtIsRejected_andStockInIsAtomic() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), loc = createLocation(admin);
        assertEquals(400, stockIn(admin, p, loc, 5, "SLOP", LocalDateTime.now(ZONE).plusDays(2)).getResponse().getStatus());
        // second item invalid (unknown location): first must roll back
        Map<String, Object> good = Map.of("productId", p, "locationId", loc, "quantity", 5, "unit", "SLOP");
        Map<String, Object> bad = Map.of("productId", p, "locationId", UUID.randomUUID().toString(), "quantity", 5, "unit", "SLOP");
        assertEquals(404, status("POST", "/api/v1/stock/in", admin, Map.of("items", List.of(good, bad))));
        assertEquals(0, remaining(p));
    }

    @Test
    void twentyParallelDeliveriesNeverOversell() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String r1 = createLocation(admin), r2 = createLocation(admin);
        stockIn(admin, p, r1, 60, "SLOP", daysAgo(2));
        stockIn(admin, p, r2, 40, "SLOP", daysAgo(1));

        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return delivery(admin, c, p, 10, "SLOP").getResponse().getStatus();
            }));
        }
        start.countDown();
        int ok = 0, shortage = 0;
        for (Future<Integer> f : results) {
            int s = f.get(120, TimeUnit.SECONDS);
            if (s == 201) ok++;
            else if (s == 422) shortage++;
            else fail("unexpected status " + s);
        }
        pool.shutdown();

        assertEquals(10, ok, "100 slop / 10 per note");
        assertEquals(10, shortage);
        assertEquals(0, remaining(p));
        assertInvariant(p);
        // numbers of the successful notes are unique
        int distinct = jdbc.queryForObject("SELECT COUNT(DISTINCT number) FROM t_delivery_note n WHERE EXISTS (SELECT 1 FROM t_stock_movement m JOIN t_stock_entry e ON e.id = m.stock_entry_id WHERE m.delivery_note_id = n.id AND e.product_id = ?::uuid)", Integer.class, p);
        assertEquals(10, distinct);
    }

    @Test
    void oppositeItemOrderDoesNotDeadlock() throws Exception {
        String admin = adminToken();
        String a = createProduct(admin, 20), b = createProduct(admin, 20), c = createCustomer(admin), loc = createLocation(admin);
        stockIn(admin, a, loc, 1000, "SLOP", daysAgo(1));
        stockIn(admin, b, loc, 1000, "SLOP", daysAgo(1));

        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            boolean flip = i % 2 == 0;
            results.add(pool.submit(() -> {
                start.await();
                return (flip ? delivery(admin, c, a, 1, "SLOP", b, 1, "SLOP") : delivery(admin, c, b, 1, "SLOP", a, 1, "SLOP"))
                        .getResponse().getStatus();
            }));
        }
        start.countDown();
        for (Future<Integer> f : results) {
            assertEquals(201, f.get(120, TimeUnit.SECONDS));
        }
        pool.shutdown();
        assertEquals(1000 - threads, remaining(a));
        assertEquals(1000 - threads, remaining(b));
        assertInvariant(a);
        assertInvariant(b);
    }

    @Test
    void numbersAreSequentialAndDoNotSkipAfterAFailedNote() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin), loc = createLocation(admin);
        stockIn(admin, p, loc, 10, "SLOP", daysAgo(1));
        int n1 = seq(delivery(admin, c, p, 1, "SLOP"));
        assertEquals(422, delivery(admin, c, p, 999, "SLOP").getResponse().getStatus());
        int n2 = seq(delivery(admin, c, p, 1, "SLOP"));
        assertEquals(n1 + 1, n2);
    }

    private int seq(MvcResult r) throws Exception {
        String number = body(r).at("/data/number").asText();
        assertTrue(number.matches("SJ/GDG-01/\\d{4}/\\d{2}/\\d{4}"), number);
        return Integer.parseInt(number.substring(number.lastIndexOf('/') + 1));
    }

    @Test
    void permissions() throws Exception {
        String admin = adminToken();
        String staff = tokenFor("ROLE_STAFF"), manager = tokenFor("ROLE_MANAGER"), warehouse = tokenFor("ROLE_WAREHOUSE_ADMIN");
        String p = createProduct(admin, 20), c = createCustomer(admin), loc = createLocation(admin);
        assertEquals(403, stockIn(manager, p, loc, 5, "SLOP", null).getResponse().getStatus());
        assertEquals(201, stockIn(staff, p, loc, 5, "SLOP", null).getResponse().getStatus());
        assertEquals(201, stockIn(warehouse, p, loc, 5, "SLOP", null).getResponse().getStatus());
        assertEquals(403, delivery(manager, c, p, 1, "SLOP").getResponse().getStatus());
        assertEquals(201, delivery(staff, c, p, 1, "SLOP").getResponse().getStatus());

        String entry = jdbc.queryForObject("SELECT id::text FROM t_stock_entry WHERE product_id = ?::uuid LIMIT 1", String.class, p);
        Map<String, Object> adj = Map.of("stockEntryId", entry, "direction", "DECREASE", "quantity", 1, "reason", "rusak");
        assertEquals(403, status("POST", "/api/v1/stock/adjust", staff, adj));
        assertEquals(200, status("POST", "/api/v1/stock/adjust", manager, adj));
        // everyone can read
        assertEquals(200, status("GET", "/api/v1/stock", staff, null));
        assertEquals(200, status("GET", "/api/v1/stock/movements", manager, null));
    }

    @Test
    void adjustRules() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin), loc = createLocation(admin);
        stockIn(admin, p, loc, 10, "SLOP", daysAgo(1));
        String entry = jdbc.queryForObject("SELECT id::text FROM t_stock_entry WHERE product_id = ?::uuid", String.class, p);

        assertEquals(400, status("POST", "/api/v1/stock/adjust", admin, Map.of("stockEntryId", entry, "direction", "DECREASE", "quantity", 1, "reason", "  ")));
        assertEquals(422, status("POST", "/api/v1/stock/adjust", admin, Map.of("stockEntryId", entry, "direction", "DECREASE", "quantity", 11, "reason", "x")));
        assertEquals(422, status("POST", "/api/v1/stock/adjust", admin, Map.of("stockEntryId", entry, "direction", "INCREASE", "quantity", 1, "reason", "x")));
        assertEquals(200, status("POST", "/api/v1/stock/adjust", admin, Map.of("stockEntryId", entry, "direction", "DECREASE", "quantity", 4, "reason", "hilang")));
        assertEquals(6, remaining(p));
        // cancelling a pick: increase back, never above what was received
        assertEquals(200, status("POST", "/api/v1/stock/adjust", admin, Map.of("stockEntryId", entry, "direction", "INCREASE", "quantity", 4, "reason", "batal SJ")));
        assertEquals(10, remaining(p));
        delivery(admin, c, p, 3, "SLOP");
        assertEquals(7, remaining(p));
        assertInvariant(p);
    }

    @Test
    void historyEndpointsReturnPagedMovementsAndBatchesInFifoOrder() throws Exception {
        String admin = adminToken();
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String r1 = createLocation(admin), r2 = createLocation(admin);
        stockIn(admin, p, r2, 7, "SLOP", daysAgo(1));
        stockIn(admin, p, r1, 9, "SLOP", daysAgo(4));
        MvcResult noteRes = delivery(admin, c, p, 2, "SLOP");
        String noteId = body(noteRes).at("/data/id").asText();

        JsonNode batches = body(call("GET", "/api/v1/stock/batches?productId=" + p, admin, null)).get("data");
        assertEquals(2, batches.size());
        assertEquals(7, batches.get(1).get("quantityRemaining").asInt());
        assertEquals(7, batches.get(0).get("quantityRemaining").asInt()); // 9 - 2, oldest first

        MvcResult moves = call("GET", "/api/v1/stock/movements?productId=" + p + "&type=OUT&size=10", admin, null);
        assertEquals(1, body(moves).get("data").size());
        assertEquals(1, body(moves).at("/pagination/totalElement").asInt());

        JsonNode note = body(call("GET", "/api/v1/delivery-notes/" + noteId, admin, null)).get("data");
        assertEquals(2, note.at("/items/0/totalSlop").asInt());
        MvcResult listed = call("GET", "/api/v1/delivery-notes?customerId=" + c, admin, null);
        assertEquals(1, body(listed).get("data").size());
        assertEquals(404, status("GET", "/api/v1/delivery-notes/" + UUID.randomUUID(), admin, null));
    }
}
