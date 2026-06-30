package com.example.platform_admin.dto;

import com.example.platform_admin.entity.PlatformBillingRecord;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Slim DTO for billing list rows. Excludes the line array so the list
 * payload stays small even for schools with many bill lines.
 */
@Getter
@Setter
public class BillingRecordSummary {
    private Long id;
    private Long schoolId;
    private String schoolName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate dueDate;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal reportedAmount;
    private BigDecimal pendingVerification;
    private BigDecimal outstandingAmount;
    private String status;
    private LocalDateTime invoicedAt;
    private LocalDateTime lastReportedAt;
    private LocalDateTime settledAt;

    public static BillingRecordSummary from(PlatformBillingRecord r) {
        BillingRecordSummary out = new BillingRecordSummary();
        out.id = r.getId();
        out.schoolId = r.getSchoolId();
        out.schoolName = r.getSchoolName();
        out.periodStart = r.getPeriodStart();
        out.periodEnd = r.getPeriodEnd();
        out.dueDate = r.getDueDate();
        BigDecimal total = r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = r.getPaidAmount() != null ? r.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal reported = r.getReportedAmount() != null ? r.getReportedAmount() : BigDecimal.ZERO;
        out.totalAmount = total;
        out.paidAmount = paid;
        out.reportedAmount = reported;
        out.pendingVerification = reported.subtract(paid).max(BigDecimal.ZERO);
        out.outstandingAmount = total.subtract(paid).max(BigDecimal.ZERO);
        out.status = r.getStatus();
        out.invoicedAt = r.getInvoicedAt();
        out.lastReportedAt = r.getLastReportedAt();
        out.settledAt = r.getSettledAt();
        return out;
    }
}
