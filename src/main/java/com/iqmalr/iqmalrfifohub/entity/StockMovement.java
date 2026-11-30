package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.AdjustDirection;
import com.iqmalr.iqmalrfifohub.constant.DbBash;
import com.iqmalr.iqmalrfifohub.constant.MovementType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

// Append-only audit trail. No update/delete endpoints exist.
@Getter
@Setter
@Entity
@Table(name = DbBash.STOCK_MOVEMENT)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_entry_id", nullable = false)
    private StockEntry stockEntry;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MovementType type;
    @Enumerated(EnumType.STRING)
    private AdjustDirection direction;
    @Column(nullable = false)
    private Integer quantity;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_note_id")
    private DeliveryNote deliveryNote;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id")
    private StockTransfer transfer;
    private String reason;
    private String reference;
    @Column(nullable = false)
    private UUID createdBy;
    @CreationTimestamp
    private LocalDateTime createdAt;
}
