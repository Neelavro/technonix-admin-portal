package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.service.SchoolMetricsPollerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Admin-triggered metric polls. The actual scheduled pull runs nightly via
 * {@link SchoolMetricsPollerService#nightlyPollAll()}.
 */
@RestController
@RequestMapping("/api/school-metrics")
@RequiredArgsConstructor
public class SchoolMetricsController {

    private final SchoolMetricsPollerService poller;

    /** Trigger an immediate poll for one school. */
    @PostMapping("/schools/{id}/refresh")
    public ResponseEntity<ApiResponse> refreshOne(@PathVariable Long id) {
        try {
            var snap = poller.pollOne(id);
            String msg = "SUCCESS".equals(snap.getFetchStatus())
                    ? "Metrics refreshed"
                    : "Poll failed: " + snap.getFetchError();
            return ResponseEntity.ok(ApiResponse.success(msg, snap));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /** Trigger an immediate poll for every configured school. */
    @PostMapping("/refresh-all")
    public ResponseEntity<ApiResponse> refreshAll() {
        var result = poller.pollAll();
        String msg = String.format("Polled %d ok, %d failed, %d skipped",
                result.succeeded(), result.failed(), result.skipped());
        return ResponseEntity.ok(ApiResponse.success(msg, result));
    }
}
