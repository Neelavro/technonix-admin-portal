package com.example.platform_admin.service;

import com.example.platform_admin.entity.School;
import com.example.platform_admin.entity.SchoolMetricSnapshot;
import com.example.platform_admin.repository.SchoolMetricSnapshotRepository;
import com.example.platform_admin.repository.SchoolRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Polls each school's GET /api/platform/metrics endpoint, parses the response,
 * and writes a row to school_metric_snapshots.
 *
 * Triggered:
 *   - On a nightly cron (02:00 server time)
 *   - On-demand from the platform admin UI ("Refresh now")
 *
 * Failed pulls also create a snapshot row (with fetchStatus=FAILED and fetchError)
 * so the admin can see *why* — never silently fail.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchoolMetricsPollerService {

    private final SchoolRepository schoolRepo;
    private final SchoolMetricSnapshotRepository snapshotRepo;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();
    private final ObjectMapper json = new ObjectMapper();

    // ── Triggers ──────────────────────────────────────────────────────────

    /** Nightly batch — polls every school once. Skips schools without endpoint/secret configured. */
    @Scheduled(cron = "0 0 2 * * *")
    public void nightlyPollAll() {
        log.info("Nightly metrics poll starting");
        List<School> all = schoolRepo.findAll();
        int ok = 0, failed = 0, skipped = 0;
        for (School school : all) {
            if (!isPollable(school)) { skipped++; continue; }
            SchoolMetricSnapshot snap = pollOne(school);
            if ("SUCCESS".equals(snap.getFetchStatus())) ok++; else failed++;
        }
        log.info("Nightly poll complete — ok={} failed={} skipped={}", ok, failed, skipped);
    }

    /** Admin-triggered manual poll for one school. */
    public SchoolMetricSnapshot pollOne(Long schoolId) {
        School s = schoolRepo.findById(schoolId).orElseThrow(() ->
                new IllegalArgumentException("School not found"));
        if (!isPollable(s)) {
            throw new IllegalStateException("School has no metrics endpoint or secret configured");
        }
        return pollOne(s);
    }

    /** Admin-triggered: poll every configured school right now. */
    public PollResult pollAll() {
        List<School> all = schoolRepo.findAll();
        int ok = 0, failed = 0, skipped = 0;
        List<String> errors = new ArrayList<>();
        for (School school : all) {
            if (!isPollable(school)) { skipped++; continue; }
            SchoolMetricSnapshot snap = pollOne(school);
            if ("SUCCESS".equals(snap.getFetchStatus())) {
                ok++;
            } else {
                failed++;
                errors.add(school.getName() + ": " + snap.getFetchError());
            }
        }
        return new PollResult(ok, failed, skipped, errors);
    }

    public record PollResult(int succeeded, int failed, int skipped, List<String> errors) {}

    // ── Core ──────────────────────────────────────────────────────────────

    private boolean isPollable(School s) {
        return s.getMetricsEndpoint() != null && !s.getMetricsEndpoint().isBlank()
                && s.getMetricsSecret() != null && !s.getMetricsSecret().isBlank();
    }

    @Transactional
    public SchoolMetricSnapshot pollOne(School school) {
        SchoolMetricSnapshot snap = new SchoolMetricSnapshot();
        snap.setSchoolId(school.getId());
        snap.setSnapshotAt(LocalDateTime.now());

        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(school.getMetricsEndpoint()))
                    .timeout(Duration.ofSeconds(15))
                    .header("X-Platform-Secret", school.getMetricsSecret())
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                throw new RuntimeException("HTTP " + res.statusCode()
                        + (res.body() != null ? " — " + truncate(res.body(), 200) : ""));
            }
            snap.setMetricsJson(res.body());
            populateFlatFields(snap, json.readTree(res.body()));
            snap.setFetchStatus("SUCCESS");
            snap.setFetchError(null);
        } catch (Exception e) {
            snap.setFetchStatus("FAILED");
            snap.setFetchError(truncate(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(), 1000));
        }

        snapshotRepo.save(snap);

        // Stamp the school's last-fetch fields for at-a-glance status in the UI.
        school.setLastMetricFetchAt(snap.getSnapshotAt());
        school.setLastMetricFetchStatus(snap.getFetchStatus());
        school.setLastMetricFetchError(snap.getFetchError());
        schoolRepo.save(school);

        return snap;
    }

    /**
     * Pulls the values we want as typed columns out of the JSON blob.
     * Tolerates missing fields — older schools may not return every key.
     */
    private void populateFlatFields(SchoolMetricSnapshot snap, JsonNode root) {
        JsonNode enrollment = root.path("enrollment");
        snap.setActiveEnrollments(asLong(enrollment.path("activeNow")));
        snap.setInactiveEnrollments(asLong(enrollment.path("inactiveNow")));

        JsonNode activity = root.path("activity");
        snap.setMarksEnteredMonth(asLong(activity.path("marksEnteredThisMonth")));
        snap.setInvoicesGeneratedMonth(asLong(activity.path("invoicesGeneratedThisMonth")));
        snap.setPaymentsProcessedMonth(asLong(activity.path("paymentsProcessedThisMonth")));
        snap.setAttendanceRecordsMonth(asLong(activity.path("attendanceRecordsThisMonth")));
        snap.setLastInvoiceAt(asLocalDateTime(activity.path("lastInvoiceGeneratedAt")));
        snap.setLastPaymentAt(asLocalDateTime(activity.path("lastPaymentAt")));

        JsonNode infra = root.path("infrastructure");
        snap.setUptimeSeconds(asLong(infra.path("uptimeSeconds")));
        snap.setJvmHeapUsedMb(asLong(infra.path("jvmHeapUsedMb")));
        snap.setJvmHeapMaxMb(asLong(infra.path("jvmHeapMaxMb")));
        snap.setSystemRamUsedMb(asLong(infra.path("systemRamUsedMb")));
        snap.setSystemRamTotalMb(asLong(infra.path("systemRamTotalMb")));
        snap.setDbSizeMb(asLong(infra.path("dbSizeMb")));
        snap.setTableCount(asLong(infra.path("tableCount")));

        JsonNode traffic = root.path("traffic");
        snap.setRequestsLast24h(asLong(traffic.path("requestsLast24h")));
        snap.setPeakRequestsPerMinute(asLong(traffic.path("peakRequestsPerMinute")));
        snap.setPeakHour(asString(traffic.path("peakHour")));
        snap.setErrorRate4xx(asBigDecimal(traffic.path("errorRate4xxLast24h")));
        snap.setErrorRate5xx(asBigDecimal(traffic.path("errorRate5xxLast24h")));
        snap.setAvgResponseTimeMs(asBigDecimal(traffic.path("avgResponseTimeMs")));
    }

    private static Long asLong(JsonNode n) {
        return n == null || n.isNull() || n.isMissingNode() ? null : n.asLong();
    }
    private static String asString(JsonNode n) {
        return n == null || n.isNull() || n.isMissingNode() ? null : n.asText();
    }
    private static BigDecimal asBigDecimal(JsonNode n) {
        return n == null || n.isNull() || n.isMissingNode()
                ? null : BigDecimal.valueOf(n.asDouble());
    }
    private static LocalDateTime asLocalDateTime(JsonNode n) {
        if (n == null || n.isNull() || n.isMissingNode()) return null;
        try { return LocalDateTime.parse(n.asText()); } catch (Exception e) { return null; }
    }
    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
