package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.BillingRecordRequest;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.BillingService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;
    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse> getAll(
            @RequestParam(required = false) Long schoolId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success("Billing records retrieved",
                billingService.getAll(schoolId, status)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse> createRecord(
            @Valid @RequestBody BillingRecordRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var record = billingService.createRecord(request);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "CREATE", "BillingRecord",
                record.getId().toString(), ip, "Created billing record for school " + request.getSchoolId());
        return ResponseEntity.ok(ApiResponse.success("Billing record created", record));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Billing record retrieved", billingService.getById(id)));
    }

    @PostMapping("/{id}/invoice")
    public ResponseEntity<ApiResponse> markInvoiced(
            @PathVariable Long id,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var record = billingService.markAsInvoiced(id);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "INVOICE", "BillingRecord",
                id.toString(), ip, "Marked billing record as invoiced");
        return ResponseEntity.ok(ApiResponse.success("Billing record marked as invoiced", record));
    }

    @PostMapping("/{id}/settle")
    public ResponseEntity<ApiResponse> markSettled(
            @PathVariable Long id,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var record = billingService.markAsSettled(id);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "SETTLE", "BillingRecord",
                id.toString(), ip, "Marked billing record as settled");
        return ResponseEntity.ok(ApiResponse.success("Billing record marked as settled", record));
    }

    private Long getAdminId(Authentication auth) {
        if (auth.getDetails() instanceof java.util.Map<?, ?> details) {
            Object adminId = details.get("adminId");
            if (adminId instanceof Number n) return n.longValue();
        }
        return null;
    }
}
