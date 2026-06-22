package com.example.platform_admin.repository;

import com.example.platform_admin.entity.SchoolBillingRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchoolBillingRateRepository extends JpaRepository<SchoolBillingRate, Long> {
    List<SchoolBillingRate> findBySchoolIdOrderByCodeAsc(Long schoolId);
    List<SchoolBillingRate> findBySchoolIdAndIsActiveTrueOrderByCodeAsc(Long schoolId);
    Optional<SchoolBillingRate> findBySchoolIdAndCode(Long schoolId, String code);
    boolean existsBySchoolIdAndCode(Long schoolId, String code);
}
