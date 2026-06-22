package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse> getAuditLogs(
            @RequestParam(required = false) Long adminId,
            @RequestParam(required = false) String resource,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp"));

        if (adminId != null) {
            return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved",
                    auditLogService.getByAdmin(adminId, pageable)));
        }
        if (resource != null) {
            return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved",
                    auditLogService.getByResource(resource, pageable)));
        }
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved",
                auditLogService.getAll(pageable)));
    }
}
