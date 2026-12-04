package com.iqmalr.iqmalrfifohub;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MasterDataIntegrationTest extends AbstractIntegrationTest {

    @Test
    void productCrud_andPermissions() throws Exception {
        String admin = adminToken();
        String warehouse = tokenFor("ROLE_WAREHOUSE_ADMIN");
        String manager = tokenFor("ROLE_MANAGER");
        String staff = tokenFor("ROLE_STAFF");
        String sku = unique("SKU");
        Map<String, Object> req = Map.of("sku", sku, "name", "Djarum X", "category", "Kretek", "slopPerCarton", 20);

        assertEquals(403, status("POST", "/api/v1/products", manager, req));
        assertEquals(403, status("POST", "/api/v1/products", staff, req));
        MvcResult created = call("POST", "/api/v1/products", warehouse, req);
        assertEquals(201, created.getResponse().getStatus());
        String id = body(created).at("/data/id").asText();
        assertEquals("SLOP", body(created).at("/data/unit").asText());

        assertEquals(409, status("POST", "/api/v1/products", admin, req));
        assertEquals(200, status("GET", "/api/v1/products/" + id, staff, null));
        assertEquals(200, status("GET", "/api/v1/products/" + id, manager, null));
        assertEquals(403, status("PUT", "/api/v1/products/" + id, staff, req));
        assertEquals(403, status("DELETE", "/api/v1/products/" + id, manager, null));

        MvcResult updated = call("PUT", "/api/v1/products/" + id, admin, Map.of("sku", sku, "name", "Renamed", "category", "Kretek", "slopPerCarton", 10));
        assertEquals(200, updated.getResponse().getStatus());
        assertEquals("Renamed", body(updated).at("/data/name").asText());
        assertEquals(400, status("POST", "/api/v1/products", admin, Map.of("sku", unique("S"), "name", "n", "category", "c", "slopPerCarton", 0)));

        MvcResult list = call("GET", "/api/v1/products?q=" + sku.toLowerCase() + "&size=5", staff, null);
        assertEquals(1, body(list).get("data").size());
        assertEquals(1, body(list).at("/pagination/totalElement").asInt());

        assertEquals(200, status("DELETE", "/api/v1/products/" + id, admin, null));
        assertEquals(404, status("GET", "/api/v1/products/" + id, staff, null));
        assertEquals(0, body(call("GET", "/api/v1/products?q=" + sku, staff, null)).get("data").size());
        // code of a deleted row stays taken (history stays unambiguous)
        assertEquals(409, status("POST", "/api/v1/products", admin, req));
    }

    @Test
    void locationCodeFormatAndUniqueness() throws Exception {
        String admin = adminToken();
        assertEquals(400, status("POST", "/api/v1/locations", admin, Map.of("code", "bad-code")));
        String code = "Q-" + String.format("%02d", (int) (Math.random() * 90) + 10) + "-01-1";
        int first = status("POST", "/api/v1/locations", admin, Map.of("code", code));
        assertTrue(first == 201 || first == 409);
        assertEquals(409, status("POST", "/api/v1/locations", admin, Map.of("code", code)));
    }

    @Test
    void customerCrudAndSoftDelete() throws Exception {
        String admin = adminToken();
        String id = createCustomer(admin);
        assertEquals(200, status("GET", "/api/v1/customers/" + id, admin, null));
        assertEquals(200, status("DELETE", "/api/v1/customers/" + id, admin, null));
        assertEquals(404, status("GET", "/api/v1/customers/" + id, admin, null));
    }

    @Test
    void deletedCustomerKeepsItsDeliveryNotesReadable() throws Exception {
        String admin = adminToken();
        String product = createProduct(admin, 20);
        String loc = createLocation(admin);
        String customer = createCustomer(admin);
        assertEquals(201, stockIn(admin, product, loc, 5, "SLOP", null).getResponse().getStatus());
        MvcResult note = delivery(admin, customer, product, 3, "SLOP");
        assertEquals(201, note.getResponse().getStatus());
        String noteId = body(note).at("/data/id").asText();
        assertEquals(200, status("DELETE", "/api/v1/customers/" + customer, admin, null));
        MvcResult read = call("GET", "/api/v1/delivery-notes/" + noteId, admin, null);
        assertEquals(200, read.getResponse().getStatus());
        assertEquals("Toko Test", body(read).at("/data/customerName").asText());
    }

    @Test
    void productAndLocationWithStockCannotBeDeleted_andSlopPerCartonIsLockedOnceStocked() throws Exception {
        String admin = adminToken();
        String sku = unique("SKU");
        MvcResult p = call("POST", "/api/v1/products", admin, Map.of("sku", sku, "name", "n", "category", "c", "slopPerCarton", 20));
        String product = body(p).at("/data/id").asText();
        String loc = createLocation(admin);
        assertEquals(201, stockIn(admin, product, loc, 1, "CARTON", LocalDateTime.now(ZONE).minusDays(1)).getResponse().getStatus());

        assertEquals(409, status("DELETE", "/api/v1/products/" + product, admin, null));
        assertEquals(409, status("DELETE", "/api/v1/locations/" + loc, admin, null));
        assertEquals(409, status("PUT", "/api/v1/products/" + product, admin, Map.of("sku", sku, "name", "n", "category", "c", "slopPerCarton", 12)));
        // other fields remain editable
        assertEquals(200, status("PUT", "/api/v1/products/" + product, admin, Map.of("sku", sku, "name", "renamed", "category", "c", "slopPerCarton", 20)));
    }
}
