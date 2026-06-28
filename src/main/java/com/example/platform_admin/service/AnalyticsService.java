package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.BillingPeriodSummary;
import com.example.platform_admin.entity.SchoolBillingRate;
import com.example.platform_admin.entity.SchoolMetricSnapshot;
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
 * Dashboard data source. All money figures are platform-owner-centric
 * (TECHNONIX's earnings/dues), never what schools collect from students.
 *
 * Drives:
 *   - "This Period (current 15→15)" pie:  Gathered / Outstanding
 *   - "Lifetime" pie:                     Settled / Unsettled
 *   - Headline counters: schools, students, period billed, lifetime gathered
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final SchoolMetricSnapshotRepository snapshotRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolBillingRateRepository billingRateRepository;
    private final BillingService billingService;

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
     * Dashboard payload. Returns:
     *   totalSchools, totalStudents
     *   thisPeriod  → BillingPeriodSummary for the current 15→15 window
     *   lifetime    → BillingPeriodSummary over every bill ever generated
     *   projectedThisMonth → rate-card × enrolment estimate for schools that
     *                        don't yet have a bill row for the current period
     *
     * The legacy keys (totalMrr, totalOutstanding) are kept so older client
     * code still works while the dashboard is being upgraded.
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

        LocalDate periodStart = BillingService.currentPeriodStart();
        LocalDate periodEnd = BillingService.currentPeriodEnd();
        BillingPeriodSummary thisPeriod = billingService.summarizeForPeriod(periodStart, periodEnd);
        BillingPeriodSummary lifetime = billingService.summarizeLifetime();

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalSchools", totalSchools);
        summary.put("totalStudents", totalStudents);
        summary.put("thisPeriod", thisPeriod);
        summary.put("lifetime", lifetime);
        summary.put("projectedThisMonth", projectedThisMonth);

        // Back-compat keys for the existing simple stat cards.
        summary.put("totalMrr", lifetime.getGathered());
        BigDecimal pastOutstanding = lifetime.getOutstanding();
        BigDecimal currentOutstanding = thisPeriod.getOutstanding();
        // If no bills yet exist for the current period, fall back to projection.
        if (thisPeriod.getBillsCount() == 0) {
            currentOutstanding = projectedThisMonth;
        }
        summary.put("totalOutstanding", pastOutstanding.add(currentOutstanding));
        summary.put("unsettledPastBills", pastOutstanding);
        return summary;
    }

    /**
     * What one school owes us for THIS month based on its rate cards and
     * the latest snapshot's active enrollment count. Used as the projection
     * when no bill row exists yet for the current period.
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
