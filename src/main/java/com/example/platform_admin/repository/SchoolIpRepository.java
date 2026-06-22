package com.example.platform_admin.repository;

import com.example.platform_admin.entity.SchoolIp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchoolIpRepository extends JpaRepository<SchoolIp, Long> {
    List<SchoolIp> findBySchoolId(Long schoolId);
    Optional<SchoolIp> findBySchoolIdAndIpAddress(Long schoolId, String ipAddress);
}
