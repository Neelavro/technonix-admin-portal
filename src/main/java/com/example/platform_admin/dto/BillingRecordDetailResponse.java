package com.example.platform_admin.dto;

import com.example.platform_admin.entity.PlatformBillingRecord;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class BillingRecordDetailResponse {
    private Long id;
    private Long schoolId;
    private String schoolName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate dueDate;
    private Integer totalTransactions;
    private BigDecimal totalAmount;
    private BigDecimal commissionRate;
    private BigDecimal commissionAmount;
    private BigDecimal paidAmount;
    private BigDecimal reportedAmount;
    private BigDecimal pendingVerification; // reportedAmount − paidAmount, clamped ≥ 0
    private BigDecimal outstandingAmount;
    private String status;
    private LocalDateTime invoicedAt;
    private LocalDateTime lastReportedAt;
    private String lastReportNote;
    private LocalDateTime settledAt;
    private String notes;
    private List<BillingLineResponse> lines;

    public static BillingRecordDetailResponse from(PlatformBillingRecord r, List<BillingLineResponse> lines) {
        BillingRecordDetailResponse out = new BillingRecordDetailResponse();
        out.id = r.getId();
        out.schoolId = r.getSchoolId();
        out.schoolName = r.getSchoolName();
        out.periodStart = r.getPeriodStart();
        out.periodEnd = r.getPeriodEnd();
        out.dueDate = r.getDueDate();
        out.totalTransactions = r.getTotalTransactions();
        out.totalAmount = r.getTotalAmount();
        out.commissionRate = r.getCommissionRate();
        out.commissionAmount = r.getCommissionAmount();
        BigDecimal total = r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = r.getPaidAmount() != null ? r.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal reported = r.getReportedAmount() != null ? r.getReportedAmount() : BigDecimal.ZERO;
        out.paidAmount = paid;
        out.reportedAmount = reported;
        out.pendingVerification = reported.subtract(paid).max(BigDecimal.ZERO);
        out.outstandingAmount = total.subtract(paid).max(BigDecimal.ZERO);
        out.status = r.getStatus();
        out.invoicedAt = r.getInvoicedAt();
        out.lastReportedAt = r.getLastReportedAt();
        out.lastReportNote = r.getLastReportNote();
        out.settledAt = r.getSettledAt();
        out.notes = r.getNotes();
        out.lines = lines;
        return out;
    }
}
