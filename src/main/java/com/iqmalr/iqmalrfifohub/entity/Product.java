package com.iqmalr.iqmalrfifohub.entity;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.DbBash;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

// No @SQLRestriction on master data: stock/delivery history must still resolve soft-deleted rows.
// Repositories filter deletedAt explicitly.
@Setter
@Getter
@Entity
@Table(name = DbBash.PRODUCT)
@SQLDelete(sql = "UPDATE " + DbBash.PRODUCT + DbBash.SOFT_DELETE_SQL)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private String category;

    @Builder.Default
    @Column(nullable = false, updatable = false)
    private String unit = Constant.UNIT_SLOP;

    @Column(nullable = false)
    private Integer slopPerCarton;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    private LocalDateTime deletedAt;
}
