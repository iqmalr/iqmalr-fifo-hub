package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.entity.Location;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LocationRepository extends JpaRepository<Location, UUID> {
    Optional<Location> findByIdAndDeletedAtIsNull(UUID id);

    @Query("select l from Location l where l.deletedAt is null and "
            + "(lower(l.code) like lower(concat('%', :q, '%')) or lower(coalesce(l.description, '')) like lower(concat('%', :q, '%')))")
    Page<Location> search(@Param("q") String q, Pageable pageable);

    @Query("select l from Location l where l.deletedAt is null and l.warehouse.id = :warehouseId and "
            + "(lower(l.code) like lower(concat('%', :q, '%')) or lower(coalesce(l.description, '')) like lower(concat('%', :q, '%')))")
    Page<Location> searchInWarehouse(@Param("q") String q, @Param("warehouseId") UUID warehouseId, Pageable pageable);

    // Both include soft-deleted rows: a rack code is never reused inside its warehouse.
    boolean existsByWarehouseIdAndCode(UUID warehouseId, String code);

    boolean existsByWarehouseIdAndCodeAndIdNot(UUID warehouseId, String code, UUID id);

    boolean existsByWarehouseIdAndDeletedAtIsNull(UUID warehouseId);
}
