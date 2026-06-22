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
    private Integer totalTransactions;
    private BigDecimal totalAmount;
    private BigDecimal commissionRate;
    private BigDecimal commissionAmount;
    private String status;
    private LocalDateTime invoicedAt;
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
        out.totalTransactions = r.getTotalTransactions();
        out.totalAmount = r.getTotalAmount();
        out.commissionRate = r.getCommissionRate();
        out.commissionAmount = r.getCommissionAmount();
        out.status = r.getStatus();
        out.invoicedAt = r.getInvoicedAt();
        out.settledAt = r.getSettledAt();
        out.notes = r.getNotes();
        out.lines = lines;
        return out;
    }
}
