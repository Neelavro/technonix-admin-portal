package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.BillingRecordRequest;
import com.example.platform_admin.entity.PlatformBillingRecord;
import com.example.platform_admin.entity.School;
import com.example.platform_admin.repository.PlatformBillingRecordRepository;
import com.example.platform_admin.repository.SchoolRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BillingService {

    private final PlatformBillingRecordRepository billingRepository;
    private final SchoolRepository schoolRepository;

    public PlatformBillingRecord createRecord(BillingRecordRequest request) {
        School school = schoolRepository.findById(request.getSchoolId())
                .orElseThrow(() -> new EntityNotFoundException("School", request.getSchoolId()));

        BigDecimal commissionAmount = calculateCommission(request.getTotalAmount(), request.getCommissionRate());

        PlatformBillingRecord record = new PlatformBillingRecord();
        record.setSchoolId(request.getSchoolId());
        record.setSchoolName(school.getName());
        record.setPeriodStart(request.getPeriodStart());
        record.setPeriodEnd(request.getPeriodEnd());
        record.setTotalTransactions(request.getTotalTransactions());
        record.setTotalAmount(request.getTotalAmount());
        record.setCommissionRate(request.getCommissionRate());
        record.setCommissionAmount(commissionAmount);
        record.setStatus("PENDING");
        record.setNotes(request.getNotes());
        return billingRepository.save(record);
    }

    public PlatformBillingRecord markAsInvoiced(Long id) {
        PlatformBillingRecord record = getRecord(id);
        record.setStatus("INVOICED");
        record.setInvoicedAt(LocalDateTime.now());
        return billingRepository.save(record);
    }

    public PlatformBillingRecord markAsSettled(Long id) {
        PlatformBillingRecord record = getRecord(id);
        record.setStatus("SETTLED");
        record.setSettledAt(LocalDateTime.now());
        return billingRepository.save(record);
    }

    public List<PlatformBillingRecord> getBySchool(Long schoolId) {
        return billingRepository.findBySchoolId(schoolId);
    }

    public List<PlatformBillingRecord> getPendingBySchool(Long schoolId) {
        return billingRepository.findBySchoolIdAndStatus(schoolId, "PENDING");
    }

    public List<PlatformBillingRecord> getAllPending() {
        return billingRepository.findByStatus("PENDING");
    }

    public List<PlatformBillingRecord> getAll(Long schoolId, String status) {
        if (schoolId != null && status != null) {
            return billingRepository.findBySchoolIdAndStatus(schoolId, status);
        }
        if (schoolId != null) {
            return billingRepository.findBySchoolId(schoolId);
        }
        if (status != null) {
            return billingRepository.findByStatus(status);
        }
        return billingRepository.findAll();
    }

    public PlatformBillingRecord getById(Long id) {
        return getRecord(id);
    }

    public BigDecimal calculateCommission(BigDecimal totalAmount, BigDecimal commissionRate) {
        return totalAmount.multiply(commissionRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private PlatformBillingRecord getRecord(Long id) {
        return billingRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("BillingRecord", id));
    }
}
