package com.iqmalr.iqmalrfifohub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AbstractIntegrationTest {
    // One container pair for the whole test run (singleton pattern), reaped by Ryuk at JVM exit.
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7").withExposedPorts(6379);

    static {
        POSTGRES.start();
        REDIS.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
        r.add("spring.data.redis.host", REDIS::getHost);
        r.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;

    private static final AtomicInteger SEQ = new AtomicInteger();
    protected static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    protected static String unique(String prefix) {
        return prefix + "-" + SEQ.incrementAndGet() + "-" + UUID.randomUUID().toString().substring(0, 6);
    }

    // Every call gets its own fake client address so failed logins in one test never trip the rate limit of another.
    private static MockHttpServletRequestBuilder withIp(MockHttpServletRequestBuilder b) {
        return b.with(req -> {
            req.setRemoteAddr("10.0." + (SEQ.incrementAndGet() % 250) + "." + (SEQ.get() % 250));
            return req;
        });
    }

    protected MvcResult call(String method, String path, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder b = switch (method) {
            case "POST" -> post(path);
            case "PUT" -> put(path);
            case "PATCH" -> patch(path);
            case "DELETE" -> delete(path);
            default -> get(path);
        };
        b = withIp(b);
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            b.contentType(MediaType.APPLICATION_JSON).content(body instanceof String s ? s : json.writeValueAsString(body));
        }
        return mvc.perform(b).andReturn();
    }

    protected JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }

    protected int status(String method, String path, String token, Object body) throws Exception {
        return call(method, path, token, body).getResponse().getStatus();
    }

    protected String login(String username, String password) throws Exception {
        MvcResult r = call("POST", "/api/v1/auth/login", null, Map.of("username", username, "password", password));
        if (r.getResponse().getStatus() != 200) {
            throw new IllegalStateException("login failed " + r.getResponse().getStatus() + " " + r.getResponse().getContentAsString());
        }
        return body(r).at("/data/accessToken").asText();
    }

    protected String adminToken() throws Exception {
        return login("admin", "admin12345");
    }

    /** The warehouse created by migration V2. Tests of single-warehouse behaviour run against it. */
    protected String defaultWarehouse() {
        return jdbc.queryForObject("SELECT id::text FROM m_warehouse WHERE code = 'GDG-01'", String.class);
    }

    /** Creates a user as super admin, working in the default warehouse, and returns its token. */
    protected String tokenFor(String role) throws Exception {
        return tokenFor(role, defaultWarehouse());
    }

    /** Creates a user as super admin, assigned to exactly these warehouses, and returns its token. */
    protected String tokenFor(String role, String... warehouseIds) throws Exception {
        return login(createUser(role, warehouseIds)[1], "password123");
    }

    /** Returns {id, username}. Password is password123. */
    protected String[] createUser(String role, String... warehouseIds) throws Exception {
        String username = unique(role.toLowerCase().replace("role_", ""));
        MvcResult r = call("POST", "/api/v1/users", adminToken(), Map.of("username", username, "password", "password123", "role", role));
        if (r.getResponse().getStatus() != 201) {
            throw new IllegalStateException(r.getResponse().getContentAsString());
        }
        String id = body(r).at("/data/id").asText();
        // The shared test database holds many warehouses, so nothing is assigned automatically.
        MvcResult assigned = call("PUT", "/api/v1/users/" + id + "/warehouses", adminToken(), Map.of("warehouseIds", List.of(warehouseIds)));
        if (assigned.getResponse().getStatus() != 200) {
            throw new IllegalStateException(assigned.getResponse().getContentAsString());
        }
        return new String[]{id, username};
    }

    /** Returns {id, code}. */
    protected String[] createWarehouse(String token) throws Exception {
        String code = "T" + SEQ.incrementAndGet() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        MvcResult r = call("POST", "/api/v1/warehouses", token, Map.of("code", code, "name", "Gudang " + code));
        if (r.getResponse().getStatus() != 201) {
            throw new IllegalStateException(r.getResponse().getContentAsString());
        }
        return new String[]{body(r).at("/data/id").asText(), code};
    }

    protected String createProduct(String token, int slopPerCarton) throws Exception {
        MvcResult r = call("POST", "/api/v1/products", token, Map.of(
                "sku", unique("SKU"), "name", unique("Prod"), "category", "Kretek", "slopPerCarton", slopPerCarton));
        return body(r).at("/data/id").asText();
    }

    protected String createLocation(String token) throws Exception {
        return createLocation(token, defaultWarehouse());
    }

    protected String createLocation(String token, String warehouseId) throws Exception {
        String code = "Z-%02d-%02d-%d".formatted(SEQ.incrementAndGet() % 100, (SEQ.get() / 7) % 100, SEQ.get() % 10);
        MvcResult r = call("POST", "/api/v1/locations", token, Map.of("code", code, "description", "test", "warehouseId", warehouseId));
        if (r.getResponse().getStatus() == 409) {
            return createLocation(token, warehouseId);
        }
        return body(r).at("/data/id").asText();
    }

    protected String createCustomer(String token) throws Exception {
        MvcResult r = call("POST", "/api/v1/customers", token, Map.of("code", unique("C"), "name", "Toko Test"));
        return body(r).at("/data/id").asText();
    }

    protected MvcResult stockIn(String token, String productId, String locationId, int qty, String unit, LocalDateTime receivedAt) throws Exception {
        Map<String, Object> item = new java.util.HashMap<>(Map.of(
                "productId", productId, "locationId", locationId, "quantity", qty, "unit", unit));
        if (receivedAt != null) {
            item.put("receivedAt", receivedAt.toString());
        }
        return call("POST", "/api/v1/stock/in", token, Map.of("items", List.of(item)));
    }

    protected MvcResult delivery(String token, String customerId, Object... productQtyUnit) throws Exception {
        return deliveryFrom(token, defaultWarehouse(), customerId, productQtyUnit);
    }

    protected MvcResult deliveryFrom(String token, String warehouseId, String customerId, Object... productQtyUnit) throws Exception {
        return call("POST", "/api/v1/delivery-notes", token,
                Map.of("customerId", customerId, "warehouseId", warehouseId, "items", items(productQtyUnit)));
    }

    protected MvcResult ship(String token, String fromWarehouseId, String toWarehouseId, Object... productQtyUnit) throws Exception {
        return call("POST", "/api/v1/stock/transfers", token,
                Map.of("fromWarehouseId", fromWarehouseId, "toWarehouseId", toWarehouseId, "items", items(productQtyUnit)));
    }

    /** productRack: productId, locationId, productId, locationId, ... */
    protected MvcResult receive(String token, String transferId, String... productRack) throws Exception {
        List<Map<String, Object>> items = new java.util.ArrayList<>();
        for (int i = 0; i < productRack.length; i += 2) {
            items.add(Map.of("productId", productRack[i], "locationId", productRack[i + 1]));
        }
        return call("POST", "/api/v1/stock/transfers/" + transferId + "/receive", token, Map.of("items", items));
    }

    private static List<Map<String, Object>> items(Object... productQtyUnit) {
        List<Map<String, Object>> items = new java.util.ArrayList<>();
        for (int i = 0; i < productQtyUnit.length; i += 3) {
            items.add(Map.of("productId", productQtyUnit[i], "quantity", productQtyUnit[i + 1], "unit", productQtyUnit[i + 2]));
        }
        return items;
    }

    protected int remainingIn(String productId, String warehouseId) {
        Integer v = jdbc.queryForObject("""
                SELECT COALESCE(SUM(e.quantity_remaining),0) FROM t_stock_entry e JOIN m_location l ON l.id = e.location_id
                WHERE e.product_id = ?::uuid AND l.warehouse_id = ?::uuid""", Integer.class, productId, warehouseId);
        return v == null ? 0 : v;
    }

    /** Shipped out of a warehouse and not received yet. */
    protected int inTransit(String productId) {
        Integer v = jdbc.queryForObject("""
                SELECT COALESCE(SUM(m.quantity),0) FROM t_stock_movement m JOIN t_stock_entry e ON e.id = m.stock_entry_id
                JOIN t_stock_transfer t ON t.id = m.transfer_id
                WHERE e.product_id = ?::uuid AND m.type = 'TRANSFER_OUT' AND t.status = 'SHIPPED'""", Integer.class, productId);
        return v == null ? 0 : v;
    }

    protected int remaining(String productId) {
        Integer v = jdbc.queryForObject("SELECT COALESCE(SUM(quantity_remaining),0) FROM t_stock_entry WHERE product_id = ?::uuid", Integer.class, productId);
        return v == null ? 0 : v;
    }

    /** remaining = received + increases - decreases - out - transferred out, for every batch of the product. */
    protected void assertInvariant(String productId) {
        List<Map<String, Object>> broken = jdbc.queryForList("""
                SELECT e.id FROM t_stock_entry e WHERE e.product_id = ?::uuid AND e.quantity_remaining <>
                  e.quantity_received
                  + COALESCE((SELECT SUM(quantity) FROM t_stock_movement m WHERE m.stock_entry_id = e.id AND m.type = 'ADJUST' AND m.direction = 'INCREASE'), 0)
                  - COALESCE((SELECT SUM(quantity) FROM t_stock_movement m WHERE m.stock_entry_id = e.id AND m.type = 'ADJUST' AND m.direction = 'DECREASE'), 0)
                  - COALESCE((SELECT SUM(quantity) FROM t_stock_movement m WHERE m.stock_entry_id = e.id AND m.type IN ('OUT', 'TRANSFER_OUT')), 0)
                """, productId);
        org.junit.jupiter.api.Assertions.assertTrue(broken.isEmpty(), "invariant broken for batches " + broken);
    }
}
