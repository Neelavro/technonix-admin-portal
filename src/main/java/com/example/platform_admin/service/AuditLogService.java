package com.example.platform_admin.service;

import com.example.platform_admin.entity.PlatformAuditLog;
import com.example.platform_admin.repository.PlatformAuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final PlatformAuditLogRepository auditLogRepository;

    public void log(Long adminId, String adminUsername, String action, String resource,
                    String resourceId, String ipAddress, String details) {
        PlatformAuditLog log = new PlatformAuditLog();
        log.setAdminId(adminId);
        log.setAdminUsername(adminUsername);
        log.setAction(action);
        log.setResource(resource);
        log.setResourceId(resourceId);
        log.setIpAddress(ipAddress);
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    public Page<PlatformAuditLog> getByAdmin(Long adminId, Pageable pageable) {
        return auditLogRepository.findByAdminId(adminId, pageable);
    }

    public Page<PlatformAuditLog> getByResource(String resource, Pageable pageable) {
        return auditLogRepository.findByResource(resource, pageable);
    }

    public Page<PlatformAuditLog> getAll(Pageable pageable) {
        return auditLogRepository.findAll(pageable);
    }
}
