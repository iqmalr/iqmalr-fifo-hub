package com.iqmalr.iqmalrfifohub;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// PRD M7 (docs/prd/M5-multi-gudang.md): warehouse admin and staff write only in their own warehouses.
class WarehouseAccessIntegrationTest extends AbstractIntegrationTest {

    @Test
    void operatorsWriteOnlyInTheirWarehouse_butReadEverywhere() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String staffA = tokenFor("ROLE_STAFF", a[0]), adminA = tokenFor("ROLE_WAREHOUSE_ADMIN", a[0]);
        String staffB = tokenFor("ROLE_STAFF", b[0]), manager = tokenFor("ROLE_MANAGER");
        String p = createProduct(admin, 20), c = createCustomer(admin);
        String rackA = createLocation(admin, a[0]), rackB = createLocation(admin, b[0]);
        stockIn(admin, p, rackA, 10, "SLOP", null);
        stockIn(admin, p, rackB, 10, "SLOP", null);
        String batchB = jdbc.queryForObject("SELECT id::text FROM t_stock_entry WHERE product_id = ?::uuid AND location_id = ?::uuid", String.class, p, rackB);
        Map<String, Object> adjustB = Map.of("stockEntryId", batchB, "direction", "DECREASE", "quantity", 1, "reason", "rusak");

        // own warehouse: allowed
        assertEquals(201, stockIn(staffA, p, rackA, 1, "SLOP", null).getResponse().getStatus());
        assertEquals(201, deliveryFrom(staffA, a[0], c, p, 1, "SLOP").getResponse().getStatus());
        // another warehouse: 403 and nothing changes
        assertEquals(403, deliveryFrom(staffA, b[0], c, p, 1, "SLOP").getResponse().getStatus());
        assertEquals(403, stockIn(staffA, p, rackB, 1, "SLOP", null).getResponse().getStatus());
        assertEquals(403, status("POST", "/api/v1/stock/adjust", adminA, adjustB));
        assertEquals(403, status("POST", "/api/v1/locations", adminA, Map.of("code", "K-05-01-1", "warehouseId", b[0])));
        assertEquals(403, status("PUT", "/api/v1/locations/" + rackB, adminA, Map.of("code", "K-05-01-2")));
        assertEquals(403, status("DELETE", "/api/v1/locations/" + rackB, adminA, null));
        assertEquals(10, remainingIn(p, b[0]));
        assertEquals(201, status("POST", "/api/v1/locations", adminA, Map.of("code", "K-05-01-1", "warehouseId", a[0])));
        // reading another warehouse stays open: "which warehouse has this product?"
        MvcResult read = call("GET", "/api/v1/stock?productId=" + p + "&warehouseId=" + b[0], staffA, null);
        assertEquals(200, read.getResponse().getStatus());
        assertEquals(10, body(read).at("/data/0/totalSlop").asInt());
        assertEquals(200, status("GET", "/api/v1/stock/batches?warehouseId=" + b[0], staffA, null));
        // manager and super admin are not bound to a warehouse
        assertEquals(200, status("POST", "/api/v1/stock/adjust", manager, adjustB));
        assertEquals(200, status("POST", "/api/v1/stock/adjust", admin, adjustB));

        // transfer: shipping needs the source warehouse, receiving needs the destination
        assertEquals(403, ship(adminA, b[0], a[0], p, 1, "SLOP").getResponse().getStatus());
        MvcResult shipped = ship(adminA, a[0], b[0], p, 2, "SLOP");
        assertEquals(201, shipped.getResponse().getStatus());
        String transfer = body(shipped).at("/data/id").asText();
        assertEquals(403, receive(adminA, transfer, p, rackB).getResponse().getStatus());
        assertEquals(403, receive(staffA, transfer, p, rackB).getResponse().getStatus());
        assertEquals("SHIPPED", body(call("GET", "/api/v1/stock/transfers/" + transfer, staffA, null)).at("/data/status").asText());
        assertEquals(200, receive(staffB, transfer, p, rackB).getResponse().getStatus());
        assertInvariant(p);
    }

    @Test
    void assignmentIsSuperAdminOnly_andRemovingItTakesEffectOnTheSameToken() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String[] staff = createUser("ROLE_STAFF", a[0]);
        String staffToken = login(staff[1], "password123");
        String adminA = tokenFor("ROLE_WAREHOUSE_ADMIN", a[0]);
        String p = createProduct(admin, 20);
        String rackA = createLocation(admin, a[0]), rackB = createLocation(admin, b[0]);
        String path = "/api/v1/users/" + staff[0] + "/warehouses";

        assertEquals(403, status("PUT", path, adminA, Map.of("warehouseIds", List.of(b[0]))));
        assertEquals(403, status("PUT", path, staffToken, Map.of("warehouseIds", List.of(b[0]))));
        assertEquals(404, status("PUT", path, admin, Map.of("warehouseIds", List.of(UUID.randomUUID()))));
        assertEquals(404, status("PUT", "/api/v1/users/" + UUID.randomUUID() + "/warehouses", admin, Map.of("warehouseIds", List.of(a[0]))));
        assertEquals(400, status("PUT", path, admin, Map.of()));

        assertEquals(201, stockIn(staffToken, p, rackA, 1, "SLOP", null).getResponse().getStatus());
        assertEquals(403, stockIn(staffToken, p, rackB, 1, "SLOP", null).getResponse().getStatus());

        // move the person from A to B: no new login needed
        MvcResult moved = call("PUT", path, admin, Map.of("warehouseIds", List.of(b[0])));
        assertEquals(200, moved.getResponse().getStatus());
        assertEquals(b[0], body(moved).at("/data/warehouseIds/0").asText());
        assertEquals(403, stockIn(staffToken, p, rackA, 1, "SLOP", null).getResponse().getStatus());
        assertEquals(201, stockIn(staffToken, p, rackB, 1, "SLOP", null).getResponse().getStatus());

        assertEquals(200, status("PUT", path, admin, Map.of("warehouseIds", List.of())));
        assertEquals(403, stockIn(staffToken, p, rackB, 1, "SLOP", null).getResponse().getStatus());
        assertEquals(200, status("GET", "/api/v1/stock", staffToken, null));
    }

    @Test
    void staffCreatedByAWarehouseAdminWorksInThatAdminsWarehouses() throws Exception {
        String admin = adminToken();
        String[] a = createWarehouse(admin), b = createWarehouse(admin);
        String adminA = tokenFor("ROLE_WAREHOUSE_ADMIN", a[0]);
        String p = createProduct(admin, 20);
        String username = unique("staff");

        MvcResult created = call("POST", "/api/v1/users", adminA, Map.of("username", username, "password", "password123", "role", "ROLE_STAFF"));
        assertEquals(201, created.getResponse().getStatus());
        assertEquals(a[0], body(created).at("/data/warehouseIds/0").asText());
        String hired = login(username, "password123");
        assertEquals(201, stockIn(hired, p, createLocation(admin, a[0]), 1, "SLOP", null).getResponse().getStatus());
        assertEquals(403, stockIn(hired, p, createLocation(admin, b[0]), 1, "SLOP", null).getResponse().getStatus());
    }
}
