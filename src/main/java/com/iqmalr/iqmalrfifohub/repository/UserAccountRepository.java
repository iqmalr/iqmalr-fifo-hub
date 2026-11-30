package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
    Optional<UserAccount> findByUsername(String username);

    Page<UserAccount> findByRole(UserRole role, Pageable pageable);

    long countByRole(UserRole role);

    @Query("select count(u) > 0 from UserAccount u join u.warehouses w where u.id = :userId and w.id = :warehouseId")
    boolean hasWarehouse(@Param("userId") UUID userId, @Param("warehouseId") UUID warehouseId);
}
