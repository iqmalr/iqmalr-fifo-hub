package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.entity.DeliveryNote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface DeliveryNoteRepository extends JpaRepository<DeliveryNote, UUID>, JpaSpecificationExecutor<DeliveryNote> {
    @EntityGraph(attributePaths = {"customer", "warehouse"})
    Page<DeliveryNote> findAll(Specification<DeliveryNote> spec, Pageable pageable);
}
