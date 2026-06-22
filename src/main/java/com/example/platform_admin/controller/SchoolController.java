package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.SchoolRequest;
import com.example.platform_admin.entity.SchoolStatus;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.SchoolService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/schools")
@RequiredArgsConstructor
public class SchoolController {

    private final SchoolService schoolService;
    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse> getAllSchools(
            @RequestParam(required = false) SchoolStatus status) {
        return ResponseEntity.ok(ApiResponse.success("Schools retrieved", schoolService.getAllSchools(status)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse> createSchool(
            @Valid @RequestBody SchoolRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var school = schoolService.createSchool(request);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "CREATE", "School",
                school.getId().toString(), ip, "Created school: " + school.getName());
        return ResponseEntity.ok(ApiResponse.success("School created", school));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getSchool(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("School retrieved", schoolService.getSchool(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateSchool(
            @PathVariable Long id,
            @Valid @RequestBody SchoolRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var school = schoolService.updateSchool(id, request);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "UPDATE", "School",
                id.toString(), ip, "Updated school: " + school.getName());
        return ResponseEntity.ok(ApiResponse.success("School updated", school));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteSchool(
            @PathVariable Long id,
            Authentication auth,
            HttpServletRequest httpRequest) {
        String ip = IpExtractorUtil.extractIp(httpRequest);
        schoolService.deleteSchool(id);
        auditLogService.log(getAdminId(auth), auth.getName(), "DELETE", "School",
                id.toString(), ip, "Deleted school id: " + id);
        return ResponseEntity.ok(ApiResponse.success("School deleted"));
    }

    @GetMapping("/{id}/ips")
    public ResponseEntity<ApiResponse> getIps(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("IPs retrieved", schoolService.getIps(id)));
    }

    @PostMapping("/{id}/ips")
    public ResponseEntity<ApiResponse> addIp(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Authentication auth,
            HttpServletRequest httpRequest) {
        String ipAddress = body.get("ipAddress");
        String label = body.get("label");
        var schoolIp = schoolService.addIp(id, ipAddress, label);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "ADD_IP", "SchoolIp",
                schoolIp.getId().toString(), ip, "Added IP " + ipAddress + " to school " + id);
        return ResponseEntity.ok(ApiResponse.success("IP added", schoolIp));
    }

    @DeleteMapping("/{id}/ips/{ipId}")
    public ResponseEntity<ApiResponse> removeIp(
            @PathVariable Long id,
            @PathVariable Long ipId,
            Authentication auth,
            HttpServletRequest httpRequest) {
        String ip = IpExtractorUtil.extractIp(httpRequest);
        schoolService.removeIp(ipId);
        auditLogService.log(getAdminId(auth), auth.getName(), "REMOVE_IP", "SchoolIp",
                ipId.toString(), ip, "Removed IP id " + ipId + " from school " + id);
        return ResponseEntity.ok(ApiResponse.success("IP removed"));
    }

    @GetMapping("/{id}/products")
    public ResponseEntity<ApiResponse> getProducts(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Products retrieved", schoolService.getActiveProducts(id)));
    }

    @SuppressWarnings("unchecked")
    private Long getAdminId(Authentication auth) {
        if (auth.getDetails() instanceof java.util.Map<?, ?> details) {
            Object adminId = details.get("adminId");
            if (adminId instanceof Number n) return n.longValue();
        }
        return null;
    }
}
