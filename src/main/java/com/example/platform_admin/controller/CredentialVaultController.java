package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.CredentialAccessRequest;
import com.example.platform_admin.dto.CredentialRequest;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.CredentialVaultService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/credentials")
@RequiredArgsConstructor
public class CredentialVaultController {

    private final CredentialVaultService credentialVaultService;
    private final AuditLogService auditLogService;

    @GetMapping("/school/{schoolId}")
    public ResponseEntity<ApiResponse> listCredentials(@PathVariable Long schoolId) {
        return ResponseEntity.ok(ApiResponse.success("Credentials listed",
                credentialVaultService.listCredentials(schoolId)));
    }

    @PostMapping("/school/{schoolId}")
    public ResponseEntity<ApiResponse> storeCredential(
            @PathVariable Long schoolId,
            @Valid @RequestBody CredentialRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var credential = credentialVaultService.storeCredential(schoolId, request, auth.getName());
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "STORE_CREDENTIAL",
                "SchoolCredential", credential.getId().toString(), ip,
                "Stored credential for service: " + request.getService() + " school: " + schoolId);
        return ResponseEntity.ok(ApiResponse.success("Credential stored", credential.getId()));
    }

    @PostMapping("/school/{schoolId}/{service}/reveal")
    public ResponseEntity<ApiResponse> revealCredential(
            @PathVariable Long schoolId,
            @PathVariable String service,
            @Valid @RequestBody CredentialAccessRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        String ip = IpExtractorUtil.extractIp(httpRequest);
        String plaintext = credentialVaultService.getCredential(
                schoolId, service, request.getAccessReason(), auth.getName(), getAdminId(auth), ip);
        return ResponseEntity.ok(ApiResponse.success("Credential revealed", plaintext));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteCredential(
            @PathVariable Long id,
            Authentication auth,
            HttpServletRequest httpRequest) {
        String ip = IpExtractorUtil.extractIp(httpRequest);
        credentialVaultService.deleteCredential(id);
        auditLogService.log(getAdminId(auth), auth.getName(), "DELETE_CREDENTIAL",
                "SchoolCredential", id.toString(), ip, "Deleted credential id: " + id);
        return ResponseEntity.ok(ApiResponse.success("Credential deleted"));
    }

    private Long getAdminId(Authentication auth) {
        if (auth.getDetails() instanceof java.util.Map<?, ?> details) {
            Object adminId = details.get("adminId");
            if (adminId instanceof Number n) return n.longValue();
        }
        return null;
    }
}
