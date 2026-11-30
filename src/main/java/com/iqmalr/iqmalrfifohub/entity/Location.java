package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.DbBash;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = DbBash.LOCATION)
@SQLDelete(sql = "UPDATE " + DbBash.LOCATION + DbBash.SOFT_DELETE_SQL)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Location {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    // Unique per warehouse (uq_location_warehouse_code), not globally.
    @Column(nullable = false)
    private String code;
    // A rack never moves to another warehouse: that would move its stock without a trace.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false, updatable = false)
    private Warehouse warehouse;
    private String description;
    private Integer capacity;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}
