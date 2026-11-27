package com.iqmalr.iqmalrfifohub.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "m_locations")
public class Location {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private Integer id;
    @Column( unique = true, nullable = false)
    private String code;
    @Column( nullable = false)
    private String description;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}
