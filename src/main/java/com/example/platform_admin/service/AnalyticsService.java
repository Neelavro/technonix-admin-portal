package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.entity.SchoolMetricSnapshot;
import com.example.platform_admin.repository.SchoolMetricSnapshotRepository;
import com.example.platform_admin.repository.SchoolRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final ObjectMapper objectMapper = new ObjectMapper();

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

    public Map<String, Object> getPlatformSummary() {
        long totalSchools = schoolRepository.count();

        long totalStudents = 0;
        BigDecimal totalMrr = BigDecimal.ZERO;
        BigDecimal totalOutstanding = BigDecimal.ZERO;

        // Walk each school, pick its latest snapshot (if any), accumulate.
        for (Long schoolId : schoolRepository.findAll().stream().map(s -> s.getId()).toList()) {
            var latest = snapshotRepository.findTopBySchoolIdOrderBySnapshotAtDesc(schoolId);
            if (latest.isEmpty()) continue;
            var s = latest.get();
            if (s.getActiveEnrollments() != null) totalStudents += s.getActiveEnrollments();
            BigDecimal[] finance = parseFinance(s.getMetricsJson());
            totalMrr         = totalMrr.add(finance[0]);
            totalOutstanding = totalOutstanding.add(finance[1]);
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalSchools", totalSchools);
        summary.put("totalStudents", totalStudents);
        summary.put("totalMrr", totalMrr);
        summary.put("totalOutstanding", totalOutstanding);
        return summary;
    }

    /**
     * Extracts (totalCollected, totalOutstanding) from the metricsJson blob's
     * `finance` block. Returns zeros if missing or malformed — never throws.
     */
    private BigDecimal[] parseFinance(String metricsJson) {
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        if (metricsJson == null || metricsJson.isBlank()) {
            return new BigDecimal[]{collected, outstanding};
        }
        try {
            JsonNode root = objectMapper.readTree(metricsJson);
            JsonNode finance = root.get("finance");
            if (finance != null) {
                if (finance.hasNonNull("totalCollected")) {
                    collected = new BigDecimal(finance.get("totalCollected").asText());
                }
                if (finance.hasNonNull("totalOutstanding")) {
                    outstanding = new BigDecimal(finance.get("totalOutstanding").asText());
                }
            }
        } catch (Exception ignored) {
            // Snapshot may be older / partial; treat as zeros.
        }
        return new BigDecimal[]{collected, outstanding};
    }
}
