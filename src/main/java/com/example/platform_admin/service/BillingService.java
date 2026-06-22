package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.*;
import com.example.platform_admin.entity.*;
import com.example.platform_admin.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BillingService {

    private final PlatformBillingRecordRepository billingRepository;
    private final PlatformBillingLineRepository lineRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolBillingRateRepository rateRepository;
    private final SchoolMetricSnapshotRepository snapshotRepository;

    // ── Legacy single-amount create (kept for backward compatibility) ─────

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

    // ── Auto-generation from rates + snapshot ─────────────────────────────

    /**
     * Generates an invoice for one school × one month using their configured
     * active rates and the latest successful metrics snapshot.
     *
     *   - PER_ENROLLMENT  → qty = activeEnrollments from snapshot, total = qty × amount
     *   - FLAT_MONTHLY    → qty = 1, total = amount
     *   - ONE_TIME        → skipped (admin adds manually after generation)
     *
     * Always PENDING after generation — admin can edit lines, then mark Invoiced.
     */
    @Transactional
    public BillingRecordDetailResponse generateMonthlyInvoice(GenerateBillingRequest req) {
        School school = schoolRepository.findById(req.getSchoolId())
                .orElseThrow(() -> new EntityNotFoundException("School", req.getSchoolId()));

        LocalDate periodStart = LocalDate.of(req.getYear(), req.getMonth(), 1);
        LocalDate periodEnd = periodStart.withDayOfMonth(periodStart.lengthOfMonth());

        List<SchoolBillingRate> rates =
                rateRepository.findBySchoolIdAndIsActiveTrueOrderByCodeAsc(req.getSchoolId());
        if (rates.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No active billing rates configured for this school. "
                            + "Set them up in the School → Billing Rates tab first.");
        }

        // Latest successful snapshot for the per-enrollment count.
        Long activeEnrollments = snapshotRepository
                .findTopBySchoolIdAndFetchStatusOrderBySnapshotAtDesc(req.getSchoolId(), "SUCCESS")
                .map(s -> s.getActiveEnrollments() != null ? s.getActiveEnrollments() : 0L)
                .orElse(0L);

        // Create the header.
        PlatformBillingRecord record = new PlatformBillingRecord();
        record.setSchoolId(school.getId());
        record.setSchoolName(school.getName());
        record.setPeriodStart(periodStart);
        record.setPeriodEnd(periodEnd);
        record.setStatus("PENDING");
        record.setNotes("Auto-generated from active rates + latest metrics snapshot");
        record.setTotalAmount(BigDecimal.ZERO);
        record.setCommissionAmount(BigDecimal.ZERO);
        record.setCommissionRate(BigDecimal.ZERO);
        record.setTotalTransactions(0);
        PlatformBillingRecord saved = billingRepository.save(record);

        // Build one line per applicable rate.
        BigDecimal total = BigDecimal.ZERO;
        int txnCount = 0;
        List<BillingLineResponse> lineDtos = new ArrayList<>();
        for (SchoolBillingRate rate : rates) {
            int qty;
            String descSuffix;
            switch (rate.getRateType()) {
                case PER_ENROLLMENT -> {
                    qty = activeEnrollments.intValue();
                    descSuffix = "Active enrollments at " + LocalDate.now();
                }
                case FLAT_MONTHLY -> {
                    qty = 1;
                    descSuffix = "Flat monthly charge";
                }
                case ONE_TIME -> {
                    continue; // Skip — admin adds manually if needed.
                }
                default -> { continue; }
            }
            if (qty <= 0) continue;

            BigDecimal lineTotal = rate.getAmount().multiply(BigDecimal.valueOf(qty))
                    .setScale(2, RoundingMode.HALF_UP);
            PlatformBillingLine line = new PlatformBillingLine();
            line.setBillingRecordId(saved.getId());
            line.setCategoryCode(rate.getCode());
            line.setCategoryName(rate.getName());
            line.setRateType(rate.getRateType());
            line.setRateAmount(rate.getAmount());
            line.setQuantity(qty);
            line.setLineTotal(lineTotal);
            line.setDescription(descSuffix);
            PlatformBillingLine savedLine = lineRepository.save(line);
            lineDtos.add(BillingLineResponse.from(savedLine));

            total = total.add(lineTotal);
            txnCount += qty;
        }

        // Update header totals.
        saved.setTotalAmount(total);
        saved.setTotalTransactions(txnCount);
        billingRepository.save(saved);

        return BillingRecordDetailResponse.from(saved, lineDtos);
    }

    // ── Line editing (PENDING only) ───────────────────────────────────────

    @Transactional
    public BillingLineResponse addLine(Long recordId, BillingLineRequest req) {
        PlatformBillingRecord record = getRecord(recordId);
        requirePending(record);
        PlatformBillingLine line = new PlatformBillingLine();
        line.setBillingRecordId(recordId);
        line.setCategoryCode(req.getCategoryCode().trim().toUpperCase());
        line.setCategoryName(req.getCategoryName().trim());
        line.setRateType(req.getRateType());
        line.setRateAmount(req.getRateAmount());
        line.setQuantity(req.getQuantity());
        line.setLineTotal(req.getRateAmount().multiply(BigDecimal.valueOf(req.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP));
        line.setDescription(req.getDescription());
        PlatformBillingLine saved = lineRepository.save(line);
        recalcTotal(record);
        return BillingLineResponse.from(saved);
    }

    @Transactional
    public BillingLineResponse updateLine(Long recordId, Long lineId, BillingLineRequest req) {
        PlatformBillingRecord record = getRecord(recordId);
        requirePending(record);
        PlatformBillingLine line = lineRepository.findById(lineId).orElseThrow(() ->
                new EntityNotFoundException("BillingLine", lineId));
        if (!line.getBillingRecordId().equals(recordId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Line not found on this record");
        }
        line.setCategoryCode(req.getCategoryCode().trim().toUpperCase());
        line.setCategoryName(req.getCategoryName().trim());
        line.setRateType(req.getRateType());
        line.setRateAmount(req.getRateAmount());
        line.setQuantity(req.getQuantity());
        line.setLineTotal(req.getRateAmount().multiply(BigDecimal.valueOf(req.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP));
        line.setDescription(req.getDescription());
        PlatformBillingLine saved = lineRepository.save(line);
        recalcTotal(record);
        return BillingLineResponse.from(saved);
    }

    @Transactional
    public void deleteLine(Long recordId, Long lineId) {
        PlatformBillingRecord record = getRecord(recordId);
        requirePending(record);
        PlatformBillingLine line = lineRepository.findById(lineId).orElseThrow(() ->
                new EntityNotFoundException("BillingLine", lineId));
        if (!line.getBillingRecordId().equals(recordId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Line not found on this record");
        }
        lineRepository.delete(line);
        recalcTotal(record);
    }

    private void recalcTotal(PlatformBillingRecord record) {
        List<PlatformBillingLine> lines = lineRepository.findByBillingRecordIdOrderByIdAsc(record.getId());
        BigDecimal total = lines.stream()
                .map(PlatformBillingLine::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int txns = lines.stream().mapToInt(PlatformBillingLine::getQuantity).sum();
        record.setTotalAmount(total);
        record.setTotalTransactions(txns);
        billingRepository.save(record);
    }

    private static void requirePending(PlatformBillingRecord record) {
        if (!"PENDING".equals(record.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Can only edit lines while status is PENDING (current: " + record.getStatus() + ")");
        }
    }

    // ── Status transitions ────────────────────────────────────────────────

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

    // ── Reads ─────────────────────────────────────────────────────────────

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

    public BillingRecordDetailResponse getDetail(Long id) {
        PlatformBillingRecord record = getRecord(id);
        List<BillingLineResponse> lines = lineRepository.findByBillingRecordIdOrderByIdAsc(id).stream()
                .map(BillingLineResponse::from)
                .toList();
        return BillingRecordDetailResponse.from(record, lines);
    }

    public BigDecimal calculateCommission(BigDecimal totalAmount, BigDecimal commissionRate) {
        if (totalAmount == null || commissionRate == null) return BigDecimal.ZERO;
        return totalAmount.multiply(commissionRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private PlatformBillingRecord getRecord(Long id) {
        return billingRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("BillingRecord", id));
    }
}
