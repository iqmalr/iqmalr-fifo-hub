package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.DbBash;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

// No @SQLRestriction: racks, delivery notes and transfers must still resolve a soft-deleted warehouse.
@Getter
@Setter
@Entity
@Table(name = DbBash.WAREHOUSE)
@SQLDelete(sql = "UPDATE " + DbBash.WAREHOUSE + DbBash.SOFT_DELETE_SQL)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Warehouse {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    // Part of every document number (SJ/<code>/...), so it cannot change after creation.
    @Column(unique = true, nullable = false, updatable = false, length = 20)
    private String code;
    @Column(nullable = false)
    private String name;
    private String address;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}
