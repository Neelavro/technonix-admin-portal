package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One row per successful (or failed) metric pull from a school.
 * Holds typed columns for the values we query frequently + a raw JSON blob
 * of the full response for everything else.
 */
@Entity
@Table(
    name = "school_metric_snapshots",
    indexes = {
        @Index(name = "idx_metric_school_snapshot_at", columnList = "school_id, snapshot_at"),
        @Index(name = "idx_metric_fetch_status", columnList = "fetch_status")
    }
)
@Getter
@Setter
public class SchoolMetricSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    /** When the snapshot was taken (set by us on save). */
    @Column(name = "snapshot_at", nullable = false)
    private LocalDateTime snapshotAt;

    /** Date convenience field — derived from snapshotAt for "latest per day" queries. */
    @Column(name = "snapshot_date")
    private LocalDate snapshotDate;

    // ── Enrollment ────────────────────────────────────────────────────────
    @Column(name = "active_enrollments")
    private Long activeEnrollments;
    @Column(name = "inactive_enrollments")
    private Long inactiveEnrollments;

    // ── Activity (this month at snapshot time) ────────────────────────────
    @Column(name = "marks_entered_month")
    private Long marksEnteredMonth;
    @Column(name = "invoices_generated_month")
    private Long invoicesGeneratedMonth;
    @Column(name = "payments_processed_month")
    private Long paymentsProcessedMonth;
    @Column(name = "attendance_records_month")
    private Long attendanceRecordsMonth;
    @Column(name = "last_payment_at")
    private LocalDateTime lastPaymentAt;
    @Column(name = "last_invoice_at")
    private LocalDateTime lastInvoiceAt;

    // ── Infrastructure ────────────────────────────────────────────────────
    @Column(name = "uptime_seconds")
    private Long uptimeSeconds;
    @Column(name = "jvm_heap_used_mb")
    private Long jvmHeapUsedMb;
    @Column(name = "jvm_heap_max_mb")
    private Long jvmHeapMaxMb;
    @Column(name = "system_ram_used_mb")
    private Long systemRamUsedMb;
    @Column(name = "system_ram_total_mb")
    private Long systemRamTotalMb;
    @Column(name = "db_size_mb")
    private Long dbSizeMb;
    @Column(name = "table_count")
    private Long tableCount;

    // ── Traffic ───────────────────────────────────────────────────────────
    @Column(name = "requests_last_24h")
    private Long requestsLast24h;
    @Column(name = "peak_requests_per_minute")
    private Long peakRequestsPerMinute;
    @Column(name = "peak_hour", length = 8)
    private String peakHour;
    @Column(name = "error_rate_4xx", precision = 8, scale = 4)
    private BigDecimal errorRate4xx;
    @Column(name = "error_rate_5xx", precision = 8, scale = 4)
    private BigDecimal errorRate5xx;
    @Column(name = "avg_response_time_ms", precision = 10, scale = 2)
    private BigDecimal avgResponseTimeMs;

    /** Full raw response for everything not captured in typed columns. */
    @Column(name = "metrics_json", columnDefinition = "LONGTEXT")
    private String metricsJson;

    /** SUCCESS or FAILED — set by the poller. */
    @Column(name = "fetch_status", length = 20)
    private String fetchStatus;
    @Column(name = "fetch_error", length = 1000)
    private String fetchError;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (snapshotAt == null) snapshotAt = LocalDateTime.now();
        if (snapshotDate == null) snapshotDate = snapshotAt.toLocalDate();
    }
}
