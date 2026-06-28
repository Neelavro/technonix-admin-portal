package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.*;
import com.example.platform_admin.entity.*;
import com.example.platform_admin.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BillingService {

    private final PlatformBillingRecordRepository billingRepository;
    private final PlatformBillingLineRepository lineRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolBillingRateRepository rateRepository;
    private final SchoolMetricSnapshotRepository snapshotRepository;

    /** Day-of-month at which one billing period closes and the next opens. */
    private static final int CYCLE_DAY = 15;
    /** Bills are due this many days after period_end. */
    private static final int DUE_GRACE_DAYS = 15;

    // ── Period math (15 → 15) ─────────────────────────────────────────────

    /**
     * Returns the period that "today" belongs to.
     *   today ∈ [start, end)  where start = previous 15th and end = next 15th.
     *
     * Example:
     *   today = Jun 10 → period = May 15 → Jun 15
     *   today = Jun 20 → period = Jun 15 → Jul 15
     */
    public static LocalDate[] periodFor(LocalDate today) {
        LocalDate start;
        if (today.getDayOfMonth() >= CYCLE_DAY) {
            start = today.withDayOfMonth(CYCLE_DAY);
        } else {
            start = today.minusMonths(1).withDayOfMonth(CYCLE_DAY);
        }
        LocalDate end = start.plusMonths(1);
        return new LocalDate[]{start, end};
    }

    public static LocalDate currentPeriodStart() { return periodFor(LocalDate.now())[0]; }
    public static LocalDate currentPeriodEnd()   { return periodFor(LocalDate.now())[1]; }
    public static LocalDate dueDateFor(LocalDate periodEnd) { return periodEnd.plusDays(DUE_GRACE_DAYS); }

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
        record.setDueDate(request.getPeriodEnd() != null ? dueDateFor(request.getPeriodEnd()) : null);
        record.setTotalTransactions(request.getTotalTransactions());
        record.setTotalAmount(request.getTotalAmount());
        record.setCommissionRate(request.getCommissionRate());
        record.setCommissionAmount(commissionAmount);
        record.setPaidAmount(BigDecimal.ZERO);
        record.setStatus("PENDING");
        record.setNotes(request.getNotes());
        return billingRepository.save(record);
    }

    // ── Auto-generation from rates + snapshot ─────────────────────────────

    /**
     * Generate a bill for ONE school for the current 15→15 period.
     * Skips silently (returns existing) if a bill already exists for that
     * (school, period) tuple so the bulk job is idempotent.
     */
    @Transactional
    public BillingRecordDetailResponse generateForCurrentPeriod(Long schoolId) {
        LocalDate[] period = periodFor(LocalDate.now());
        return generateForPeriod(schoolId, period[0], period[1]);
    }

    @Transactional
    public BillingRecordDetailResponse generateForPeriod(Long schoolId,
                                                          LocalDate periodStart,
                                                          LocalDate periodEnd) {
        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() -> new EntityNotFoundException("School", schoolId));

        // Idempotent: if a bill already exists for this exact period, return its detail.
        Optional<PlatformBillingRecord> existing = billingRepository
                .findBySchoolIdAndPeriodStartAndPeriodEnd(schoolId, periodStart, periodEnd);
        if (existing.isPresent()) {
            return getDetail(existing.get().getId());
        }

        List<SchoolBillingRate> rates =
                rateRepository.findBySchoolIdAndIsActiveTrueOrderByCodeAsc(schoolId);
        if (rates.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No active billing rates configured for this school.");
        }

        // Latest successful snapshot for the per-enrollment count.
        Long activeEnrollments = snapshotRepository
                .findTopBySchoolIdAndFetchStatusOrderBySnapshotAtDesc(schoolId, "SUCCESS")
                .map(s -> s.getActiveEnrollments() != null ? s.getActiveEnrollments() : 0L)
                .orElse(0L);

        PlatformBillingRecord record = new PlatformBillingRecord();
        record.setSchoolId(school.getId());
        record.setSchoolName(school.getName());
        record.setPeriodStart(periodStart);
        record.setPeriodEnd(periodEnd);
        record.setDueDate(dueDateFor(periodEnd));
        record.setStatus("PENDING");
        record.setPaidAmount(BigDecimal.ZERO);
        record.setNotes("Auto-generated 15→15 cycle from active rates + latest metrics snapshot");
        record.setTotalAmount(BigDecimal.ZERO);
        record.setCommissionAmount(BigDecimal.ZERO);
        record.setCommissionRate(BigDecimal.ZERO);
        record.setTotalTransactions(0);
        record.setInvoicedAt(LocalDateTime.now());
        PlatformBillingRecord saved = billingRepository.save(record);

        BigDecimal total = BigDecimal.ZERO;
        int txnCount = 0;
        List<BillingLineResponse> lineDtos = new ArrayList<>();
        for (SchoolBillingRate rate : rates) {
            int qty;
            String descSuffix;
            switch (rate.getRateType()) {
                case PER_ENROLLMENT -> {
                    qty = activeEnrollments.intValue();
                    descSuffix = "Active enrollments × ৳" + rate.getAmount();
                }
                case FLAT_MONTHLY -> {
                    qty = 1;
                    descSuffix = "Flat monthly charge";
                }
                case ONE_TIME -> { continue; }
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

        saved.setTotalAmount(total);
        saved.setTotalTransactions(txnCount);
        saved.setCommissionAmount(total); // Platform "commission" = the full bill on this model.
        billingRepository.save(saved);

        return BillingRecordDetailResponse.from(saved, lineDtos);
    }

    /**
     * Legacy entry-point still used by the existing "Generate Invoice" dialog.
     * Maps year/month to the 15→15 period that contains the 15th of that month.
     */
    @Transactional
    public BillingRecordDetailResponse generateMonthlyInvoice(GenerateBillingRequest req) {
        LocalDate periodStart = LocalDate.of(req.getYear(), req.getMonth(), CYCLE_DAY);
        LocalDate periodEnd = periodStart.plusMonths(1);
        return generateForPeriod(req.getSchoolId(), periodStart, periodEnd);
    }

    /**
     * Bulk-create one bill per school for the current 15→15 period.
     * Returns the count of bills created (existing ones are skipped).
     */
    @Transactional
    public BulkGenerateResult generateForAllSchoolsCurrentPeriod() {
        LocalDate[] period = periodFor(LocalDate.now());
        BulkGenerateResult result = new BulkGenerateResult();
        result.setPeriodStart(period[0]);
        result.setPeriodEnd(period[1]);
        List<String> errors = new ArrayList<>();
        int created = 0, skipped = 0, failed = 0;
        for (School school : schoolRepository.findAll()) {
            try {
                Optional<PlatformBillingRecord> existing = billingRepository
                        .findBySchoolIdAndPeriodStartAndPeriodEnd(school.getId(), period[0], period[1]);
                if (existing.isPresent()) {
                    skipped++;
                    continue;
                }
                generateForPeriod(school.getId(), period[0], period[1]);
                created++;
            } catch (ResponseStatusException ex) {
                failed++;
                errors.add(school.getName() + ": " + ex.getReason());
            } catch (Exception ex) {
                failed++;
                errors.add(school.getName() + ": " + ex.getMessage());
            }
        }
        result.setCreated(created);
        result.setSkipped(skipped);
        result.setFailed(failed);
        result.setErrors(errors);
        return result;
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
        record.setCommissionAmount(total);
        record.setTotalTransactions(txns);
        deriveStatus(record);
        billingRepository.save(record);
    }

    private static void requirePending(PlatformBillingRecord record) {
        BigDecimal paid = record.getPaidAmount() != null ? record.getPaidAmount() : BigDecimal.ZERO;
        if (paid.compareTo(BigDecimal.ZERO) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot edit lines on a bill with payments recorded");
        }
    }

    // ── Status / payment ─────────────────────────────────────────────────

    /**
     * Status is derived from paidAmount vs totalAmount:
     *   paid >= total > 0 → SETTLED
     *   paid > 0          → PARTIAL
     *   paid == 0         → PENDING
     */
    private void deriveStatus(PlatformBillingRecord r) {
        BigDecimal total = r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = r.getPaidAmount() != null ? r.getPaidAmount() : BigDecimal.ZERO;
        if (total.signum() > 0 && paid.compareTo(total) >= 0) {
            r.setStatus("SETTLED");
            if (r.getSettledAt() == null) r.setSettledAt(LocalDateTime.now());
        } else if (paid.signum() > 0) {
            r.setStatus("PARTIAL");
            r.setSettledAt(null);
        } else {
            r.setStatus("PENDING");
            r.setSettledAt(null);
        }
    }

    @Transactional
    public BillingRecordDetailResponse recordPayment(Long recordId, RecordPaymentRequest req) {
        PlatformBillingRecord record = getRecord(recordId);
        BigDecimal total = record.getTotalAmount() != null ? record.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = record.getPaidAmount() != null ? record.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal newPaid = paid.add(req.getAmount()).setScale(2, RoundingMode.HALF_UP);
        if (newPaid.compareTo(total) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Payment of ৳" + req.getAmount()
                            + " would exceed bill total ৳" + total
                            + " (current paid: ৳" + paid + ")");
        }
        record.setPaidAmount(newPaid);
        if (req.getNote() != null && !req.getNote().isBlank()) {
            String existing = record.getNotes() == null ? "" : record.getNotes();
            String stamp = LocalDate.now() + ": +৳" + req.getAmount() + " (" + req.getNote().trim() + ")";
            record.setNotes(existing.isBlank() ? stamp : (existing + "\n" + stamp));
        }
        deriveStatus(record);
        billingRepository.save(record);
        return getDetail(recordId);
    }

    public PlatformBillingRecord markAsInvoiced(Long id) {
        PlatformBillingRecord record = getRecord(id);
        record.setStatus("INVOICED");
        record.setInvoicedAt(LocalDateTime.now());
        return billingRepository.save(record);
    }

    public PlatformBillingRecord markAsSettled(Long id) {
        PlatformBillingRecord record = getRecord(id);
        BigDecimal total = record.getTotalAmount() != null ? record.getTotalAmount() : BigDecimal.ZERO;
        record.setPaidAmount(total);
        deriveStatus(record);
        return billingRepository.save(record);
    }

    // ── Reads ─────────────────────────────────────────────────────────────

    public List<PlatformBillingRecord> getBySchool(Long schoolId) {
        return billingRepository.findBySchoolIdOrderByPeriodStartDesc(schoolId);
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

    /**
     * Paginated search used by the platform Bills list page.
     * statusMode is one of OUTSTANDING / SETTLED / ALL.
     */
    public Page<PlatformBillingRecord> searchPaged(LocalDate periodStart,
                                                    LocalDate periodEnd,
                                                    String nameQuery,
                                                    String statusMode,
                                                    int page, int size) {
        String mode = (statusMode == null || "ALL".equalsIgnoreCase(statusMode))
                ? null : statusMode.toUpperCase();
        String name = (nameQuery == null || nameQuery.isBlank()) ? null : nameQuery.trim();
        int pageIdx = Math.max(page, 0);
        int pageSize = Math.min(Math.max(size, 1), 200);
        return billingRepository.search(periodStart, periodEnd, name, mode,
                PageRequest.of(pageIdx, pageSize));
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

    // ── Period / lifetime summaries (powering the dashboard) ─────────────

    public BillingPeriodSummary summarizeForPeriod(LocalDate periodStart, LocalDate periodEnd) {
        List<PlatformBillingRecord> bills = billingRepository.findByPeriodStart(periodStart);
        return aggregate(periodStart, periodEnd, bills);
    }

    public BillingPeriodSummary summarizeLifetime() {
        List<PlatformBillingRecord> bills = billingRepository.findAll();
        return aggregate(null, null, bills);
    }

    private BillingPeriodSummary aggregate(LocalDate start, LocalDate end,
                                            List<PlatformBillingRecord> bills) {
        BigDecimal billed = BigDecimal.ZERO;
        BigDecimal gathered = BigDecimal.ZERO;
        long settled = 0, partial = 0, pending = 0;
        for (PlatformBillingRecord b : bills) {
            BigDecimal t = b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO;
            BigDecimal p = b.getPaidAmount()  != null ? b.getPaidAmount()  : BigDecimal.ZERO;
            billed = billed.add(t);
            gathered = gathered.add(p);
            if (t.signum() > 0 && p.compareTo(t) >= 0) settled++;
            else if (p.signum() > 0) partial++;
            else pending++;
        }
        return BillingPeriodSummary.of(start, end, billed, gathered, bills.size(),
                settled, partial, pending);
    }
}
