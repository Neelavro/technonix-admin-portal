package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.MetricSnapshotRequest;
import com.example.platform_admin.service.AnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @PostMapping("/snapshots")
    public ResponseEntity<ApiResponse> saveSnapshot(@Valid @RequestBody MetricSnapshotRequest request) {
        var snapshot = analyticsService.saveSnapshot(request);
        return ResponseEntity.ok(ApiResponse.success("Snapshot saved", snapshot));
    }

    @GetMapping("/snapshots/{schoolId}")
    public ResponseEntity<ApiResponse> getSnapshots(
            @PathVariable Long schoolId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(ApiResponse.success("Snapshots retrieved",
                analyticsService.getSnapshots(schoolId, from, to)));
    }

    @GetMapping("/snapshots/{schoolId}/latest")
    public ResponseEntity<ApiResponse> getLatestSnapshot(@PathVariable Long schoolId) {
        return ResponseEntity.ok(ApiResponse.success("Latest snapshot retrieved",
                analyticsService.getLatestSnapshot(schoolId)));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse> getPlatformSummary() {
        return ResponseEntity.ok(ApiResponse.success("Platform summary", analyticsService.getPlatformSummary()));
    }
}
