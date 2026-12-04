package com.iqmalr.iqmalrfifohub.unit;

import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

final class TestData {
    static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T03:00:00Z"), ZONE);
    static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private TestData() {
    }

    static Product product(int slopPerCarton) {
        return Product.builder().id(UUID.randomUUID()).sku("SKU-" + UUID.randomUUID().toString().substring(0, 4))
                .name("Prod " + UUID.randomUUID().toString().substring(0, 4)).category("Kretek").slopPerCarton(slopPerCarton).build();
    }

    static final Warehouse WAREHOUSE = warehouse("GDG-01");

    static Warehouse warehouse(String code) {
        return Warehouse.builder().id(UUID.randomUUID()).code(code).name("Gudang " + code).build();
    }

    static Location location(String code) {
        return location(code, WAREHOUSE);
    }

    static Location location(String code, Warehouse warehouse) {
        return Location.builder().id(UUID.randomUUID()).code(code).warehouse(warehouse).build();
    }

    static Customer customer() {
        return Customer.builder().id(UUID.randomUUID()).code("C1").name("Toko").build();
    }

    static UserAccount user(UserRole role) {
        return UserAccount.builder().id(UUID.randomUUID()).username("u-" + UUID.randomUUID().toString().substring(0, 4))
                .password("hash").role(role).build();
    }

    static StockEntry entry(Product p, Location l, int received, int remaining, LocalDateTime receivedAt) {
        return StockEntry.builder().id(UUID.randomUUID()).product(p).location(l).quantityReceived(received)
                .quantityRemaining(remaining).receivedAt(receivedAt).createdBy(UUID.randomUUID()).build();
    }
}
