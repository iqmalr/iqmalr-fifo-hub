package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.entity.DeliveryNote;
import com.iqmalr.iqmalrfifohub.entity.StockEntry;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import com.iqmalr.iqmalrfifohub.entity.StockTransfer;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.UUID;

public final class StockSpecifications {
    private StockSpecifications() {
    }

    public static Specification<StockEntry> batches(UUID productId, UUID locationId, UUID warehouseId) {
        Specification<StockEntry> spec = (r, q, cb) -> cb.greaterThan(r.get("quantityRemaining"), 0);
        if (productId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("product").get("id"), productId));
        }
        if (locationId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("location").get("id"), locationId));
        }
        if (warehouseId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("location").get("warehouse").get("id"), warehouseId));
        }
        return spec;
    }

    public static Specification<StockMovement> movements(UUID productId, UUID locationId, UUID warehouseId, MovementType type, LocalDate from, LocalDate to) {
        Specification<StockMovement> spec = Specification.where(null);
        if (productId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("stockEntry").get("product").get("id"), productId));
        }
        if (locationId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("stockEntry").get("location").get("id"), locationId));
        }
        if (warehouseId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("stockEntry").get("location").get("warehouse").get("id"), warehouseId));
        }
        if (type != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("type"), type));
        }
        if (from != null) {
            spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), from.atStartOfDay()));
        }
        if (to != null) {
            spec = spec.and((r, q, cb) -> cb.lessThan(r.get("createdAt"), to.plusDays(1).atStartOfDay()));
        }
        return spec;
    }

    public static Specification<DeliveryNote> notes(UUID customerId, UUID warehouseId, LocalDate from, LocalDate to) {
        Specification<DeliveryNote> spec = Specification.where(null);
        if (customerId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("customer").get("id"), customerId));
        }
        if (warehouseId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("warehouse").get("id"), warehouseId));
        }
        if (from != null) {
            spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("issuedAt"), from.atStartOfDay()));
        }
        if (to != null) {
            spec = spec.and((r, q, cb) -> cb.lessThan(r.get("issuedAt"), to.plusDays(1).atStartOfDay()));
        }
        return spec;
    }

    /** warehouseId matches either side of the transfer. */
    public static Specification<StockTransfer> transfers(UUID warehouseId, TransferStatus status, LocalDate from, LocalDate to) {
        Specification<StockTransfer> spec = Specification.where(null);
        if (warehouseId != null) {
            spec = spec.and((r, q, cb) -> cb.or(cb.equal(r.get("fromWarehouse").get("id"), warehouseId),
                    cb.equal(r.get("toWarehouse").get("id"), warehouseId)));
        }
        if (status != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("status"), status));
        }
        if (from != null) {
            spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("shippedAt"), from.atStartOfDay()));
        }
        if (to != null) {
            spec = spec.and((r, q, cb) -> cb.lessThan(r.get("shippedAt"), to.plusDays(1).atStartOfDay()));
        }
        return spec;
    }
}
