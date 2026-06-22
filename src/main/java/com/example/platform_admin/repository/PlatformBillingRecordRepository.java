package com.example.platform_admin.repository;

import com.example.platform_admin.entity.PlatformBillingRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PlatformBillingRecordRepository extends JpaRepository<PlatformBillingRecord, Long> {
    List<PlatformBillingRecord> findBySchoolId(Long schoolId);
    List<PlatformBillingRecord> findByStatus(String status);
    List<PlatformBillingRecord> findBySchoolIdAndStatus(Long schoolId, String status);
    List<PlatformBillingRecord> findByPeriodStartBetween(LocalDate from, LocalDate to);
}
