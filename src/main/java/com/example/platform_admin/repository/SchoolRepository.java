package com.example.platform_admin.repository;

import com.example.platform_admin.entity.School;
import com.example.platform_admin.entity.SchoolStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolRepository extends JpaRepository<School, Long> {
    List<School> findByStatus(SchoolStatus status);
    List<School> findByPlan(String plan);
    boolean existsByContactEmail(String contactEmail);
    java.util.Optional<School> findByMetricsSecret(String secret);
}
