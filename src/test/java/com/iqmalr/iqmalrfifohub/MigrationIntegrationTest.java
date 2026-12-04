package com.iqmalr.iqmalrfifohub;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.*;

// Upgrades a single-warehouse (V1) database that already holds data, the way the running Docker deployment will be upgraded.
class MigrationIntegrationTest extends AbstractIntegrationTest {
    private static final String S = "legacy_v1";

    private Flyway flyway(String target) {
        return Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(S).locations("classpath:db/migration").target(target).load();
    }

    @Test
    void v1DatabaseWithDataMovesToOneDefaultWarehouse() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + S + " CASCADE");
        flyway("1").migrate();
        jdbc.execute("""
                SET search_path TO legacy_v1;
                INSERT INTO m_user_account (id, username, password, role) VALUES
                  ('00000000-0000-0000-0000-000000000001', 'boss', 'x', 'ROLE_SUPER_ADMIN'),
                  ('00000000-0000-0000-0000-000000000002', 'mgr', 'x', 'ROLE_MANAGER'),
                  ('00000000-0000-0000-0000-000000000003', 'wadmin', 'x', 'ROLE_WAREHOUSE_ADMIN'),
                  ('00000000-0000-0000-0000-000000000004', 'staff', 'x', 'ROLE_STAFF');
                INSERT INTO m_user_account (id, username, password, role, deleted_at) VALUES
                  ('00000000-0000-0000-0000-000000000005', 'gone', 'x', 'ROLE_STAFF', now());
                INSERT INTO m_location (id, code) VALUES
                  ('00000000-0000-0000-0000-0000000000a1', 'A-01-01-1'), ('00000000-0000-0000-0000-0000000000a2', 'A-01-01-2');
                INSERT INTO m_customer (id, code, name) VALUES ('00000000-0000-0000-0000-0000000000c1', 'TK-1', 'Toko');
                INSERT INTO m_product (id, name, sku, category, slop_per_carton) VALUES ('00000000-0000-0000-0000-0000000000b1', 'P', 'SKU-1', 'Kretek', 20);
                INSERT INTO t_stock_entry (id, product_id, location_id, quantity_received, quantity_remaining, received_at, created_by) VALUES
                  ('00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-0000000000a1', 10, 7, now(), '00000000-0000-0000-0000-000000000004');
                INSERT INTO t_delivery_note (id, number, customer_id, issued_at, created_by) VALUES
                  ('00000000-0000-0000-0000-0000000000d1', 'SJ/2026/11/0001', '00000000-0000-0000-0000-0000000000c1', now(), '00000000-0000-0000-0000-000000000004');
                INSERT INTO t_stock_movement (id, stock_entry_id, type, quantity, delivery_note_id, created_by) VALUES
                  ('00000000-0000-0000-0000-0000000000f1', '00000000-0000-0000-0000-0000000000e1', 'OUT', 3, '00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-000000000004');
                SET search_path TO public;
                """);

        flyway("latest").migrate();

        assertEquals(1, count("m_warehouse"));
        String warehouse = jdbc.queryForObject("SELECT id::text FROM " + S + ".m_warehouse WHERE code = 'GDG-01'", String.class);
        assertEquals(2, count("m_location WHERE warehouse_id = '" + warehouse + "'"));
        assertEquals(1, count("t_delivery_note WHERE warehouse_id = '" + warehouse + "' AND number = 'SJ/2026/11/0001'"), "old numbers are kept");
        assertEquals(1, count("t_stock_entry WHERE quantity_remaining = 7"), "stock is untouched");
        assertEquals(1, count("t_stock_movement WHERE transfer_id IS NULL"));
        // only active warehouse admin and staff get an assignment; they keep working where they worked
        assertEquals(2, count("m_user_warehouse"));
        assertEquals(2, count("m_user_warehouse uw JOIN " + S + ".m_user_account u ON u.id = uw.user_id WHERE u.username IN ('wadmin', 'staff')"));

        // rack codes are now unique per warehouse, not globally
        jdbc.update("INSERT INTO " + S + ".m_warehouse (id, code, name) VALUES ('00000000-0000-0000-0000-0000000000a9', 'GDG-02', 'Kota B')");
        jdbc.update("INSERT INTO " + S + ".m_location (id, code, warehouse_id) VALUES (gen_random_uuid(), 'A-01-01-1', '00000000-0000-0000-0000-0000000000a9')");
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO " + S + ".m_location (id, code, warehouse_id) VALUES (gen_random_uuid(), 'A-01-01-1', ?::uuid)", warehouse));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO " + S + ".m_location (id, code) VALUES (gen_random_uuid(), 'A-09-01-1')"), "a rack needs a warehouse");

        jdbc.execute("DROP SCHEMA " + S + " CASCADE");
    }

    private int count(String tableAndWhere) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + S + "." + tableAndWhere, Integer.class);
    }
}
