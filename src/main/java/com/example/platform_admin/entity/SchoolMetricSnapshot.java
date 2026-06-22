package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "school_metric_snapshots")
@Getter
@Setter
public class SchoolMetricSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long schoolId;
    private LocalDate snapshotDate;
    private Integer totalStudents;
    private Integer activeStudents;
    private Integer totalStaff;
    private BigDecimal totalFeesInvoiced;
    private BigDecimal totalFeesCollected;
    private BigDecimal platformCommission;

    @Column(columnDefinition = "VARCHAR(10) DEFAULT 'BDT'")
    private String currency = "BDT";

    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
