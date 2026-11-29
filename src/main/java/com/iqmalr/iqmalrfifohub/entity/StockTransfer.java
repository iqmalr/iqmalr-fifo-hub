package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.DbBash;
import com.iqmalr.iqmalrfifohub.constant.TransferStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

// Never deleted. The only change after creation is SHIPPED -> RECEIVED with receivedAt/receivedBy.
// What was shipped is the set of TRANSFER_OUT movements pointing at this row.
@Getter
@Setter
@Entity
@Table(name = DbBash.STOCK_TRANSFER)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransfer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true, updatable = false)
    private String number;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_warehouse_id", nullable = false, updatable = false)
    private Warehouse fromWarehouse;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_warehouse_id", nullable = false, updatable = false)
    private Warehouse toWarehouse;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferStatus status;
    @Column(nullable = false, updatable = false)
    private LocalDateTime shippedAt;
    @Column(nullable = false, updatable = false)
    private UUID shippedBy;
    private LocalDateTime receivedAt;
    private UUID receivedBy;
    @Column(updatable = false)
    private String note;
}
