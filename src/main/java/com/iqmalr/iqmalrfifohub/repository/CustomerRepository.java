package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    Optional<Customer> findByIdAndDeletedAtIsNull(UUID id);

    @Query("select c from Customer c where c.deletedAt is null and "
            + "(lower(c.code) like lower(concat('%', :q, '%')) or lower(c.name) like lower(concat('%', :q, '%')))")
    Page<Customer> search(@Param("q") String q, Pageable pageable);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, UUID id);
}
