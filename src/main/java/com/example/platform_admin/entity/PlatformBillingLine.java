package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * One line item on a {@link PlatformBillingRecord}. Each line represents
 * one billing category, with the quantity and rate snapshot frozen at
 * invoice generation time.
 *
 * Editable while the parent invoice is PENDING. After it's INVOICED or
 * SETTLED, treat as immutable.
 */
@Entity
@Table(
    name = "platform_billing_lines",
    indexes = {
        @Index(name = "idx_billing_line_record", columnList = "billing_record_id")
    }
)
@Getter
@Setter
public class PlatformBillingLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_record_id", nullable = false)
    private Long billingRecordId;

    @Column(name = "category_code", nullable = false, length = 50)
    private String categoryCode;

    @Column(name = "category_name", nullable = false, length = 255)
    private String categoryName;

    @Enumerated(EnumType.STRING)
    @Column(name = "rate_type", nullable = false, length = 30)
    private BillingRateType rateType;

    @Column(name = "rate_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal rateAmount;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "line_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotal;

    @Column(columnDefinition = "TEXT")
    private String description;
}
