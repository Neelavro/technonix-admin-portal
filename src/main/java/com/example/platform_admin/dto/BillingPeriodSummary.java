package com.example.platform_admin.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Aggregated totals for one 15→15 billing period or for lifetime.
 * Drives the dashboard "This Period" + "Lifetime" cards and pie charts.
 */
@Getter
@Setter
public class BillingPeriodSummary {
    private LocalDate periodStart;
    private LocalDate periodEnd;

    /** Σ totalAmount across bills in scope. */
    private BigDecimal billed;
    /** Σ paidAmount across bills in scope. */
    private BigDecimal gathered;
    /** billed − gathered (clamped ≥ 0). */
    private BigDecimal outstanding;

    private long billsCount;
    private long settledCount;
    private long partialCount;
    private long pendingCount;

    public static BillingPeriodSummary of(LocalDate start, LocalDate end,
                                          BigDecimal billed, BigDecimal gathered,
                                          long bills, long settled, long partial, long pending) {
        BillingPeriodSummary s = new BillingPeriodSummary();
        s.periodStart = start;
        s.periodEnd = end;
        s.billed = billed != null ? billed : BigDecimal.ZERO;
        s.gathered = gathered != null ? gathered : BigDecimal.ZERO;
        s.outstanding = s.billed.subtract(s.gathered).max(BigDecimal.ZERO);
        s.billsCount = bills;
        s.settledCount = settled;
        s.partialCount = partial;
        s.pendingCount = pending;
        return s;
    }
}
