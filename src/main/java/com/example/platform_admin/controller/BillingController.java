package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.BillingLineRequest;
import com.example.platform_admin.dto.BillingRecordRequest;
import com.example.platform_admin.dto.BillingRecordSummary;
import com.example.platform_admin.dto.BulkGenerateResult;
import com.example.platform_admin.dto.GenerateBillingRequest;
import com.example.platform_admin.dto.RecordPaymentRequest;
import com.example.platform_admin.dto.VerifyPaymentRequest;
import com.example.platform_admin.entity.PlatformBillingRecord;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.BillingService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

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

    /**
     * Paginated bill search powering the /billing/bills list page.
     *
     *   GET /api/billing/search
     *     ?periodStart=2026-06-15&periodEnd=2026-07-15   (optional)
     *     &q=greenwood                                    (school-name LIKE)
     *     &statusMode=OUTSTANDING|SETTLED|ALL             (default ALL)
     *     &page=0&size=30
     *
     * Results sorted by outstanding (total − paid) DESC.
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse> search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodEnd,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "ALL") String statusMode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        Page<PlatformBillingRecord> res = billingService.searchPaged(
                periodStart, periodEnd, q, statusMode, page, size);
        Map<String, Object> body = new HashMap<>();
        body.put("content", res.getContent().stream().map(BillingRecordSummary::from).toList());
        body.put("page", res.getNumber());
        body.put("size", res.getSize());
        body.put("totalElements", res.getTotalElements());
        body.put("totalPages", res.getTotalPages());
        return ResponseEntity.ok(ApiResponse.success("Bills retrieved", body));
    }

    /** Current 15→15 window — useful for the dashboard / list-page default filter. */
    @GetMapping("/current-period")
    public ResponseEntity<ApiResponse> getCurrentPeriod() {
        Map<String, Object> period = new HashMap<>();
        period.put("periodStart", BillingService.currentPeriodStart());
        period.put("periodEnd", BillingService.currentPeriodEnd());
        return ResponseEntity.ok(ApiResponse.success("Current billing period", period));
    }

    /**
     * All bills for one school, ordered newest first. Drives the "school
     * billing history" detail page on the platform side.
     */
    @GetMapping("/by-school/{schoolId}")
    public ResponseEntity<ApiResponse> getBySchool(@PathVariable Long schoolId) {
        var rows = billingService.getBySchool(schoolId).stream()
                .map(BillingRecordSummary::from).toList();
        return ResponseEntity.ok(ApiResponse.success("School bills", rows));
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

    /**
     * Generate one bill per school for the current 15→15 period. Idempotent —
     * skips schools that already have a bill for the period.
     */
    @PostMapping("/generate-current")
    public ResponseEntity<ApiResponse> generateCurrent(Authentication auth,
                                                        HttpServletRequest httpRequest) {
        BulkGenerateResult result = billingService.generateForAllSchoolsCurrentPeriod();
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "GENERATE_BULK", "BillingRecord",
                result.getPeriodStart().toString(), ip,
                "Bulk-generated bills for current period: created=" + result.getCreated()
                        + " skipped=" + result.getSkipped() + " failed=" + result.getFailed());
        return ResponseEntity.ok(ApiResponse.success("Bulk generation complete", result));
    }

    /**
     * Admin-side direct payment entry. Bumps verified paid_amount immediately.
     * Used when money lands without a prior school-side report (e.g. wire
     * transfer the school didn't tag).
     */
    @PostMapping("/{id}/payments")
    public ResponseEntity<ApiResponse> recordPayment(
            @PathVariable Long id,
            @Valid @RequestBody RecordPaymentRequest req,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var detail = billingService.recordPayment(id, req);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "RECORD_PAYMENT", "BillingRecord",
                id.toString(), ip,
                "Recorded payment ৳" + req.getAmount() + " (status → " + detail.getStatus() + ")");
        return ResponseEntity.ok(ApiResponse.success("Payment recorded", detail));
    }

    /**
     * Verify a school-reported payment. Body amount is optional —
     * omit to verify the full school-reported pending amount.
     */
    @PostMapping("/{id}/verify-payment")
    public ResponseEntity<ApiResponse> verifyPayment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) VerifyPaymentRequest req,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var detail = billingService.verifyPayment(id, req);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "VERIFY_PAYMENT", "BillingRecord",
                id.toString(), ip,
                "Verified payment (status → " + detail.getStatus() + ")");
        return ResponseEntity.ok(ApiResponse.success("Payment verified", detail));
    }

    /** "Send to School" — moves DRAFT → SENT. (Alias of /invoice.) */
    @PostMapping("/{id}/send")
    public ResponseEntity<ApiResponse> sendToSchool(
            @PathVariable Long id,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var record = billingService.markAsInvoiced(id);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "SEND", "BillingRecord",
                id.toString(), ip, "Sent bill to school");
        return ResponseEntity.ok(ApiResponse.success("Bill sent to school", record));
    }

    // ── Line item management (no payments yet) ───────────────────────────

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
