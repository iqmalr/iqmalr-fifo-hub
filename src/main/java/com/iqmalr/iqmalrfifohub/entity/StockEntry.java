package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.DbBash;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

// One row per received batch; received_at drives FIFO order.
@Getter
@Setter
@Entity
@Table(name = DbBash.STOCK_ENTRY)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "location_id", nullable = false)
    private Location location;
    @Column(nullable = false)
    private Integer quantityReceived;
    @Column(nullable = false)
    private Integer quantityRemaining;
    @Column(nullable = false)
    private LocalDateTime receivedAt;
    private Integer exciseYear;
    private String reference;
    @Column(nullable = false)
    private UUID createdBy;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
