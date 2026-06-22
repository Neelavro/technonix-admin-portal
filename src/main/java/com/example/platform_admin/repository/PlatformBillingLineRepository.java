package com.example.platform_admin.repository;

import com.example.platform_admin.entity.PlatformBillingLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlatformBillingLineRepository extends JpaRepository<PlatformBillingLine, Long> {
    List<PlatformBillingLine> findByBillingRecordIdOrderByIdAsc(Long billingRecordId);
    void deleteByBillingRecordId(Long billingRecordId);
}
