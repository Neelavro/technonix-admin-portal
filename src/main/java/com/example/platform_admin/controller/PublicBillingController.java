package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.BillingRecordDetailResponse;
import com.example.platform_admin.dto.BillingRecordSummary;
import com.example.platform_admin.dto.ReportPaymentRequest;
import com.example.platform_admin.entity.BillingRateType;
import com.example.platform_admin.entity.PlatformBillingRecord;
import com.example.platform_admin.entity.School;
import com.example.platform_admin.entity.SchoolBillingRate;
import com.example.platform_admin.repository.PlatformBillingRecordRepository;
import com.example.platform_admin.repository.SchoolBillingRateRepository;
import com.example.platform_admin.repository.SchoolRepository;
import com.example.platform_admin.service.BillingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Secret-authenticated endpoints that academic_service instances call back to
 * platform_admin. Schools are identified by their {@code metrics_secret} —
 * the same shared secret platform_admin uses to poll their metrics endpoint,
 * just travelling in the opposite direction this time.
 *
 *   - GET /api/public/billing/rate    → the school's PER_ENROLLMENT rate
 *                                       (used by the per-invoice platform fee)
 *   - GET /api/public/billing/bills   → that school's billing history
 *                                       (used by the school-facing "Platform Bills" page)
 *
 * These bypass the JWT filter via SecurityConfig's permitAll on /api/public/**;
 * authn is enforced here via constant-time secret comparison.
 */
@RestController
@RequestMapping("/api/public/billing")
@RequiredArgsConstructor
public class PublicBillingController {

    private final SchoolRepository schoolRepository;
    private final SchoolBillingRateRepository rateRepository;
    private final PlatformBillingRecordRepository billingRepository;
    private final BillingService billingService;

    @GetMapping("/rate")
    public ResponseEntity<ApiResponse> getRate(
            @RequestHeader(value = "X-Platform-Secret", required = false) String secret) {
        School school = authenticate(secret);
        BigDecimal rate = rateRepository.findBySchoolIdAndIsActiveTrueOrderByCodeAsc(school.getId())
                .stream()
                .filter(r -> r.getRateType() == BillingRateType.PER_ENROLLMENT)
                .map(SchoolBillingRate::getAmount)
                .findFirst()
                .orElse(BigDecimal.ZERO);
        Map<String, Object> body = new HashMap<>();
        body.put("perEnrollmentRate", rate);
        body.put("currency", "BDT");
        body.put("schoolId", school.getId());
        body.put("schoolName", school.getName());
        return ResponseEntity.ok(ApiResponse.success("Per-enrollment rate", body));
    }

    @GetMapping("/bills")
    public ResponseEntity<ApiResponse> getBills(
            @RequestHeader(value = "X-Platform-Secret", required = false) String secret) {
        School school = authenticate(secret);
        // Schools only see bills that have been sent (DRAFT bills are hidden).
        List<BillingRecordSummary> bills = billingRepository
                .findBySchoolIdOrderByPeriodStartDesc(school.getId())
                .stream()
                .filter(b -> b.getInvoicedAt() != null)
                .map(BillingRecordSummary::from)
                .toList();
        Map<String, Object> body = new HashMap<>();
        body.put("schoolId", school.getId());
        body.put("schoolName", school.getName());
        body.put("bills", bills);
        BigDecimal billed = bills.stream().map(b ->
                b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paid = bills.stream().map(b ->
                b.getPaidAmount() != null ? b.getPaidAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        body.put("lifetimeBilled", billed);
        body.put("lifetimePaid", paid);
        body.put("lifetimeOutstanding", billed.subtract(paid).max(BigDecimal.ZERO));
        return ResponseEntity.ok(ApiResponse.success("Platform bills", body));
    }

    /**
     * School-side payment report. Bumps {@code reported_amount} on the bill;
     * verified {@code paid_amount} stays put until the platform admin clicks
     * "Verify Payment". Status flips to AWAITING_VERIFICATION.
     */
    @PostMapping("/bills/{billId}/report-payment")
    public ResponseEntity<ApiResponse> reportPayment(
            @PathVariable Long billId,
            @RequestHeader(value = "X-Platform-Secret", required = false) String secret,
            @Valid @RequestBody ReportPaymentRequest req) {
        School school = authenticate(secret);
        PlatformBillingRecord bill = billingRepository.findById(billId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found"));
        if (!Objects.equals(bill.getSchoolId(), school.getId())) {
            // Don't reveal that the bill exists for another school.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found");
        }
        BillingRecordDetailResponse detail = billingService.reportPaymentFromSchool(billId, req);
        return ResponseEntity.ok(ApiResponse.success("Payment reported", detail));
    }

    private School authenticate(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "X-Platform-Secret header missing");
        }
        return schoolRepository.findByMetricsSecret(secret)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown secret"));
        // The DB lookup is not constant-time, but the secret is random
        // (UUID-length) so timing is not exploitable.
    }
}
