package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "platform_billing_records",
    indexes = {
        @Index(name = "idx_billing_school", columnList = "schoolId"),
        @Index(name = "idx_billing_status", columnList = "status"),
        @Index(name = "idx_billing_period", columnList = "periodStart,periodEnd")
    }
)
@Getter
@Setter
public class PlatformBillingRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long schoolId;
    private String schoolName;
    private LocalDate periodStart;
    private LocalDate periodEnd;

    /** period_end + 15 days. */
    private LocalDate dueDate;

    private Integer totalTransactions;
    private BigDecimal totalAmount;
    private BigDecimal commissionRate;
    private BigDecimal commissionAmount;

    /**
     * What the school claims they have paid, cumulative.
     * Bumped when school clicks "Mark as Paid" on their Platform Bills page.
     */
    @Column(name = "reported_amount", precision = 15, scale = 2)
    private BigDecimal reportedAmount;

    @Column(name = "last_reported_at")
    private LocalDateTime lastReportedAt;

    /** Last note attached to a school-side payment report (txn ref, etc.). */
    @Column(name = "last_report_note", columnDefinition = "TEXT")
    private String lastReportNote;

    /**
     * What the platform has VERIFIED was paid, cumulative. Bumped when the
     * platform admin clicks "Verify Payment" (or "Record Payment" manually).
     * Status is derived from this vs total + reported_amount + invoiced_at:
     *
     *   invoiced_at IS NULL          → DRAFT
     *   reported > paid              → AWAITING_VERIFICATION
     *   paid >= total > 0            → SETTLED
     *   paid > 0 && paid < total     → PARTIAL
     *   otherwise (invoiced, no pay) → SENT
     */
    @Column(precision = 15, scale = 2)
    private BigDecimal paidAmount;

    private String status;

    /** When the bill was sent to the school (was previously "invoiced"). */
    private LocalDateTime invoicedAt;
    private LocalDateTime settledAt;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @PrePersist
    protected void onCreate() {
        if (paidAmount == null) paidAmount = BigDecimal.ZERO;
        if (reportedAmount == null) reportedAmount = BigDecimal.ZERO;
    }
}
