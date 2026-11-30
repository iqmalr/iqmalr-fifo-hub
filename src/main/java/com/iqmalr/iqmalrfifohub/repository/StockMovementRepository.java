package com.iqmalr.iqmalrfifohub.repository;

import com.iqmalr.iqmalrfifohub.constant.MovementType;
import com.iqmalr.iqmalrfifohub.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
public interface StockMovementRepository extends JpaRepository<StockMovement, UUID>, JpaSpecificationExecutor<StockMovement> {
    @EntityGraph(attributePaths = {"stockEntry", "stockEntry.product", "stockEntry.location", "stockEntry.location.warehouse",
            "deliveryNote", "transfer"})
    Page<StockMovement> findAll(Specification<StockMovement> spec, Pageable pageable);

    @Query("select m from StockMovement m join fetch m.stockEntry e join fetch e.product join fetch e.location "
            + "where m.deliveryNote.id = :noteId order by e.product.name, e.product.id, e.receivedAt, e.createdAt")
    List<StockMovement> findByDeliveryNote(@Param("noteId") UUID noteId);

    @Query("select m from StockMovement m join fetch m.stockEntry e join fetch e.product join fetch e.location "
            + "where m.transfer.id = :transferId and m.type = :type order by e.product.name, e.product.id, e.receivedAt, e.createdAt")
    List<StockMovement> findByTransfer(@Param("transferId") UUID transferId, @Param("type") MovementType type);

    @Query("select count(m) > 0 from StockMovement m where m.stockEntry.product.id = :productId "
            + "and m.type = com.iqmalr.iqmalrfifohub.constant.MovementType.TRANSFER_OUT "
            + "and m.transfer.status = com.iqmalr.iqmalrfifohub.constant.TransferStatus.SHIPPED")
    boolean existsInTransit(@Param("productId") UUID productId);

    // Stock that left a warehouse and was not received yet: [productId, slop] per product.
    @Query("select e.product.id, sum(m.quantity) from StockMovement m join m.stockEntry e "
            + "where m.type = com.iqmalr.iqmalrfifohub.constant.MovementType.TRANSFER_OUT "
            + "and m.transfer.status = com.iqmalr.iqmalrfifohub.constant.TransferStatus.SHIPPED group by e.product.id")
    List<Object[]> sumInTransitByProduct();
}
