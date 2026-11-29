package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WarehouseRepository extends JpaRepository<Warehouse, UUID> {
    Optional<Warehouse> findByIdAndDeletedAtIsNull(UUID id);

    List<Warehouse> findByDeletedAtIsNull();

    long countByDeletedAtIsNull();

    @Query("select w from Warehouse w where w.deletedAt is null and "
            + "(lower(w.code) like lower(concat('%', :q, '%')) or lower(w.name) like lower(concat('%', :q, '%')))")
    Page<Warehouse> search(@Param("q") String q, Pageable pageable);

    // Includes soft-deleted rows: a code is never reused, old document numbers still carry it.
    boolean existsByCode(String code);
}
