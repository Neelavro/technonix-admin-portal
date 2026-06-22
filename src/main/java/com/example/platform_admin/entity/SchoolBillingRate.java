package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One billing category configured for one school. The platform owner can have
 * different sets of rates per school — e.g. School A pays 10 BDT × enrollment
 * monthly + 5000 admission fee one-time; School B pays a flat 8000 BDT/month.
 */
@Entity
@Table(
    name = "school_billing_rates",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_billing_rate_school_code",
                          columnNames = {"school_id", "code"})
    },
    indexes = {
        @Index(name = "idx_billing_rate_school", columnList = "school_id"),
        @Index(name = "idx_billing_rate_active", columnList = "is_active")
    }
)
@Getter
@Setter
public class SchoolBillingRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    /** Short stable identifier, e.g. "PER_ENROLLMENT" or "ADMISSION". */
    @Column(nullable = false, length = 50)
    private String code;

    /** Display name shown on the invoice line, e.g. "Per-Enrollment Service Fee". */
    @Column(nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "rate_type", nullable = false, length = 30)
    private BillingRateType rateType;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (isActive == null) isActive = true;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
