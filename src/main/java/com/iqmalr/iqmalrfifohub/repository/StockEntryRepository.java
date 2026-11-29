package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.entity.StockEntry;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface StockEntryRepository extends JpaRepository<StockEntry, UUID>, JpaSpecificationExecutor<StockEntry> {
    // FIFO order across every rack of ONE warehouse: a delivery never takes stock from another warehouse.
    // Callers must hold the product row lock (see ProductRepository#findByIdForUpdate).
    @Query("select e from StockEntry e join fetch e.location l where e.product.id = :productId "
            + "and l.warehouse.id = :warehouseId and e.quantityRemaining > 0 "
            + "order by e.receivedAt asc, e.createdAt asc")
    List<StockEntry> findFifo(@Param("productId") UUID productId, @Param("warehouseId") UUID warehouseId);

    @Query("select coalesce(sum(e.quantityRemaining), 0) from StockEntry e where e.product.id = :productId")
    long sumRemaining(@Param("productId") UUID productId);

    @EntityGraph(attributePaths = {"product", "location", "location.warehouse"})
    List<StockEntry> findAll(Specification<StockEntry> spec, Sort sort);

    boolean existsByProductId(UUID productId);

    boolean existsByProductIdAndQuantityRemainingGreaterThan(UUID productId, int quantity);

    boolean existsByLocationIdAndQuantityRemainingGreaterThan(UUID locationId, int quantity);
}
