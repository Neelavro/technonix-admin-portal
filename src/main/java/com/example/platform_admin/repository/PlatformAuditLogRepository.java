package com.example.platform_admin.repository;

import com.example.platform_admin.entity.PlatformAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PlatformAuditLogRepository extends JpaRepository<PlatformAuditLog, Long> {
    Page<PlatformAuditLog> findByAdminId(Long adminId, Pageable pageable);
    Page<PlatformAuditLog> findByResource(String resource, Pageable pageable);
    List<PlatformAuditLog> findByTimestampBetween(LocalDateTime from, LocalDateTime to);
}
