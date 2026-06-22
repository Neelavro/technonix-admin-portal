package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.BillingRateRequest;
import com.example.platform_admin.dto.BillingRateResponse;
import com.example.platform_admin.service.BillingRateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/schools/{schoolId}/billing-rates")
@RequiredArgsConstructor
public class BillingRateController {

    private final BillingRateService service;

    @GetMapping
    public ResponseEntity<ApiResponse> list(@PathVariable Long schoolId) {
        List<BillingRateResponse> rates = service.list(schoolId);
        return ResponseEntity.ok(ApiResponse.success("OK", rates));
    }

    @PostMapping
    public ResponseEntity<ApiResponse> create(@PathVariable Long schoolId,
                                               @Valid @RequestBody BillingRateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Billing rate created", service.create(schoolId, req)));
    }

    @PutMapping("/{rateId}")
    public ResponseEntity<ApiResponse> update(@PathVariable Long schoolId,
                                               @PathVariable Long rateId,
                                               @Valid @RequestBody BillingRateRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Billing rate updated",
                service.update(schoolId, rateId, req)));
    }

    @DeleteMapping("/{rateId}")
    public ResponseEntity<ApiResponse> delete(@PathVariable Long schoolId,
                                               @PathVariable Long rateId) {
        service.delete(schoolId, rateId);
        return ResponseEntity.ok(ApiResponse.success("Billing rate deleted", null));
    }
}
