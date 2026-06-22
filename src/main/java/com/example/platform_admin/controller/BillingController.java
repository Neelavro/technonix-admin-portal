package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.BillingLineRequest;
import com.example.platform_admin.dto.BillingRecordRequest;
import com.example.platform_admin.dto.GenerateBillingRequest;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.BillingService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

    /** Full detail including line items — used by the invoice detail page. */
    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse> getDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Billing detail retrieved",
                billingService.getDetail(id)));
    }

    /** Auto-generate a monthly invoice for one school using their active rates + latest snapshot. */
    @PostMapping("/generate")
    public ResponseEntity<ApiResponse> generate(
            @Valid @RequestBody GenerateBillingRequest req,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var detail = billingService.generateMonthlyInvoice(req);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "GENERATE", "BillingRecord",
                detail.getId().toString(), ip,
                "Generated invoice for school " + req.getSchoolId()
                        + " period " + req.getYear() + "-" + req.getMonth());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Invoice generated", detail));
    }

    // ── Line item management (PENDING records only) ──────────────────────

    @PostMapping("/{id}/lines")
    public ResponseEntity<ApiResponse> addLine(
            @PathVariable Long id,
            @Valid @RequestBody BillingLineRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Line added", billingService.addLine(id, req)));
    }

    @PutMapping("/{id}/lines/{lineId}")
    public ResponseEntity<ApiResponse> updateLine(
            @PathVariable Long id,
            @PathVariable Long lineId,
            @Valid @RequestBody BillingLineRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Line updated",
                billingService.updateLine(id, lineId, req)));
    }

    @DeleteMapping("/{id}/lines/{lineId}")
    public ResponseEntity<ApiResponse> deleteLine(
            @PathVariable Long id,
            @PathVariable Long lineId) {
        billingService.deleteLine(id, lineId);
        return ResponseEntity.ok(ApiResponse.success("Line deleted", null));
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
