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
     * Cumulative paid against this bill. Status is derived from this:
     *   paid >= total → SETTLED, paid > 0 → PARTIAL, paid == 0 → PENDING.
     */
    @Column(precision = 15, scale = 2)
    private BigDecimal paidAmount;

    private String status;

    private LocalDateTime invoicedAt;
    private LocalDateTime settledAt;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @PrePersist
    protected void onCreate() {
        if (paidAmount == null) paidAmount = BigDecimal.ZERO;
    }
}
