package com.example.platform_admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class MetricSnapshotRequest {

    @NotNull(message = "School ID is required")
    private Long schoolId;

    @NotNull(message = "Snapshot date is required")
    private LocalDate snapshotDate;

    private Integer totalStudents;
    private Integer activeStudents;
    private Integer totalStaff;
    private BigDecimal totalFeesInvoiced;
    private BigDecimal totalFeesCollected;
    private BigDecimal platformCommission;
    private String currency = "BDT";
}
