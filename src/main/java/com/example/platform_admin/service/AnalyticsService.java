package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.MetricSnapshotRequest;
import com.example.platform_admin.entity.SchoolMetricSnapshot;
import com.example.platform_admin.repository.SchoolMetricSnapshotRepository;
import com.example.platform_admin.repository.SchoolRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final SchoolMetricSnapshotRepository snapshotRepository;
    private final SchoolRepository schoolRepository;

    public SchoolMetricSnapshot saveSnapshot(MetricSnapshotRequest request) {
        SchoolMetricSnapshot snapshot = new SchoolMetricSnapshot();
        snapshot.setSchoolId(request.getSchoolId());
        snapshot.setSnapshotDate(request.getSnapshotDate());
        snapshot.setTotalStudents(request.getTotalStudents());
        snapshot.setActiveStudents(request.getActiveStudents());
        snapshot.setTotalStaff(request.getTotalStaff());
        snapshot.setTotalFeesInvoiced(request.getTotalFeesInvoiced());
        snapshot.setTotalFeesCollected(request.getTotalFeesCollected());
        snapshot.setPlatformCommission(request.getPlatformCommission());
        snapshot.setCurrency(request.getCurrency() != null ? request.getCurrency() : "BDT");
        return snapshotRepository.save(snapshot);
    }

    public List<SchoolMetricSnapshot> getSnapshots(Long schoolId, LocalDate from, LocalDate to) {
        if (from != null && to != null) {
            return snapshotRepository.findBySchoolIdAndSnapshotDateBetween(schoolId, from, to);
        }
        return snapshotRepository.findBySchoolId(schoolId);
    }

    public SchoolMetricSnapshot getLatestSnapshot(Long schoolId) {
        return snapshotRepository.findTopBySchoolIdOrderBySnapshotDateDesc(schoolId)
                .orElseThrow(() -> new EntityNotFoundException("No snapshots found for school " + schoolId));
    }

    public Map<String, Object> getPlatformSummary() {
        long totalSchools = schoolRepository.count();
        List<SchoolMetricSnapshot> allSnapshots = snapshotRepository.findAll();

        int totalStudents = allSnapshots.stream()
                .mapToInt(s -> s.getTotalStudents() != null ? s.getTotalStudents() : 0)
                .sum();

        BigDecimal totalMrr = allSnapshots.stream()
                .map(s -> s.getTotalFeesCollected() != null ? s.getTotalFeesCollected() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCommission = allSnapshots.stream()
                .map(s -> s.getPlatformCommission() != null ? s.getPlatformCommission() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOutstanding = allSnapshots.stream()
                .map(s -> {
                    BigDecimal invoiced = s.getTotalFeesInvoiced() != null ? s.getTotalFeesInvoiced() : BigDecimal.ZERO;
                    BigDecimal collected = s.getTotalFeesCollected() != null ? s.getTotalFeesCollected() : BigDecimal.ZERO;
                    return invoiced.subtract(collected);
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalSchools", totalSchools);
        summary.put("totalStudents", totalStudents);
        summary.put("totalMrr", totalMrr);
        summary.put("totalCommission", totalCommission);
        summary.put("totalOutstanding", totalOutstanding);
        return summary;
    }
}
