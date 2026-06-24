package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.entity.BillingRateType;
import com.example.platform_admin.entity.PlatformBillingRecord;
import com.example.platform_admin.entity.SchoolBillingRate;
import com.example.platform_admin.entity.SchoolMetricSnapshot;
import com.example.platform_admin.repository.PlatformBillingRecordRepository;
import com.example.platform_admin.repository.SchoolBillingRateRepository;
import com.example.platform_admin.repository.SchoolMetricSnapshotRepository;
import com.example.platform_admin.repository.SchoolRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rebuilt on top of the new metric-poll architecture. The fields used by the
 * platform dashboard are derived from the latest auto-poll snapshot per school:
 *   - totalStudents     ← sum of latest activeEnrollments
 *   - totalMrr          ← sum of finance.totalCollected (parsed from metricsJson)
 *   - totalOutstanding  ← sum of finance.totalOutstanding
 * Missing values are treated as zero; the dashboard tolerates partial data.
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final SchoolMetricSnapshotRepository snapshotRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolBillingRateRepository billingRateRepository;
    private final PlatformBillingRecordRepository billingRecordRepository;

    public List<SchoolMetricSnapshot> getSnapshots(Long schoolId, LocalDate from, LocalDate to) {
        if (from != null && to != null) {
            return snapshotRepository.findBySchoolIdAndSnapshotDateBetween(schoolId, from, to);
        }
        return snapshotRepository.findBySchoolIdOrderBySnapshotAtDesc(schoolId);
    }

    public SchoolMetricSnapshot getLatestSnapshot(Long schoolId) {
        return snapshotRepository.findTopBySchoolIdOrderBySnapshotAtDesc(schoolId)
                .orElseThrow(() -> new EntityNotFoundException("No snapshots found for school " + schoolId));
    }

    /**
     * Platform-owner-centric summary. Every money figure is what TECHNONIX
     * has earned / is owed, never what the schools themselves are collecting.
     *
     *   totalStudents     — total active enrolments across every school
     *                       (drives the "what's my reach" metric)
     *   totalMrr          — sum of billing_records.commission_amount where
     *                       status = SETTLED. This is platform's *realised*
     *                       revenue — schools that have actually paid us.
     *   totalOutstanding  — (unsettled past bills) + (projected current month
     *                       from rate-cards × latest enrolments). What
     *                       schools collectively still owe us.
     *   projectedThisMonth, unsettledPastBills — the two halves of
     *                       totalOutstanding, exposed separately so the UI
     *                       can show them split.
     */
    public Map<String, Object> getPlatformSummary() {
        long totalSchools = schoolRepository.count();
        long totalStudents = 0;
        BigDecimal projectedThisMonth = BigDecimal.ZERO;

        for (Long schoolId : schoolRepository.findAll().stream().map(s -> s.getId()).toList()) {
            var latest = snapshotRepository.findTopBySchoolIdOrderBySnapshotAtDesc(schoolId);
            if (latest.isEmpty()) continue;
            var s = latest.get();
            if (s.getActiveEnrollments() != null) totalStudents += s.getActiveEnrollments();
            projectedThisMonth = projectedThisMonth.add(
                    computeProjectedForSchool(schoolId, s.getActiveEnrollments()));
        }

        // Platform revenue actually realised: SETTLED billing records only.
        BigDecimal totalMrr = billingRecordRepository.findAll().stream()
                .filter(r -> r.getStatus() != null
                          && "SETTLED".equalsIgnoreCase(r.getStatus())
                          && r.getCommissionAmount() != null)
                .map(PlatformBillingRecord::getCommissionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Past bills still unpaid by schools.
        BigDecimal unsettledPastBills = billingRecordRepository.findAll().stream()
                .filter(r -> r.getStatus() != null
                          && !"SETTLED".equalsIgnoreCase(r.getStatus())
                          && r.getCommissionAmount() != null)
                .map(PlatformBillingRecord::getCommissionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOutstanding = unsettledPastBills.add(projectedThisMonth);

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalSchools", totalSchools);
        summary.put("totalStudents", totalStudents);
        summary.put("totalMrr", totalMrr);
        summary.put("totalOutstanding", totalOutstanding);
        summary.put("projectedThisMonth", projectedThisMonth);
        summary.put("unsettledPastBills", unsettledPastBills);
        return summary;
    }

    /**
     * What one school owes us for THIS month based on its rate cards and
     * the latest snapshot's active enrollment count.
     *
     * Public so the per-school detail page (and the school-facing
     * "what do I owe" view) can call the exact same calculation.
     */
    public BigDecimal computeProjectedForSchool(Long schoolId, Long activeEnrollments) {
        BigDecimal total = BigDecimal.ZERO;
        List<SchoolBillingRate> rates = billingRateRepository
                .findBySchoolIdAndIsActiveTrueOrderByCodeAsc(schoolId);
        long enrolments = activeEnrollments != null ? activeEnrollments : 0L;
        for (SchoolBillingRate rate : rates) {
            if (rate.getAmount() == null) continue;
            switch (rate.getRateType()) {
                case PER_ENROLLMENT -> total = total.add(
                        rate.getAmount().multiply(BigDecimal.valueOf(enrolments)));
                case FLAT_MONTHLY   -> total = total.add(rate.getAmount());
                case ONE_TIME       -> { /* not auto-accrued each month */ }
            }
        }
        return total;
    }

}
