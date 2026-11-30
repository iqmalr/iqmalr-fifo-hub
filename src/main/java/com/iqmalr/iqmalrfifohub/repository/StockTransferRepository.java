package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import com.iqmalr.iqmalrfifohub.entity.StockTransfer;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface StockTransferRepository extends JpaRepository<StockTransfer, UUID>, JpaSpecificationExecutor<StockTransfer> {
    @EntityGraph(attributePaths = {"fromWarehouse", "toWarehouse"})
    Page<StockTransfer> findAll(Specification<StockTransfer> spec, Pageable pageable);

    // Row lock so two people cannot receive the same shipment.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from StockTransfer t where t.id = :id")
    Optional<StockTransfer> findByIdForUpdate(@Param("id") UUID id);

    @Query("select count(t) > 0 from StockTransfer t where t.status = :status "
            + "and (t.fromWarehouse.id = :warehouseId or t.toWarehouse.id = :warehouseId)")
    boolean existsByWarehouseAndStatus(@Param("warehouseId") UUID warehouseId, @Param("status") TransferStatus status);
}
