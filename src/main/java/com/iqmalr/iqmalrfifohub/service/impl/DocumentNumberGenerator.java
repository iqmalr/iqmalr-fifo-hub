package com.iqmalr.iqmalrfifohub.service.impl;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

// Atomic counter per document type, warehouse and month. Runs inside the caller's transaction: a rollback also
// rolls the counter back, so numbers are neither duplicated nor skipped. PostgreSQL-specific (INSERT ... ON CONFLICT ... RETURNING).
@Component
@RequiredArgsConstructor
public class DocumentNumberGenerator {
    private final EntityManager entityManager;

    /** e.g. next("SJ", "GDG-01", now) returns SJ/GDG-01/2026/11/0001. */
    public String next(String documentCode, String warehouseCode, LocalDateTime now) {
        String key = "%s-%s-%d-%02d".formatted(documentCode, warehouseCode, now.getYear(), now.getMonthValue());
        Number value = (Number) entityManager.createNativeQuery(
                        "INSERT INTO t_sequence (key, value) VALUES (:key, 1) "
                                + "ON CONFLICT (key) DO UPDATE SET value = t_sequence.value + 1 RETURNING value")
                .setParameter("key", key)
                .getSingleResult();
        return "%s/%s/%d/%02d/%04d".formatted(documentCode, warehouseCode, now.getYear(), now.getMonthValue(), value.longValue());
    }
}
