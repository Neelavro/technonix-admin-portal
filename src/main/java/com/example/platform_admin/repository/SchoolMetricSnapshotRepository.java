package com.example.platform_admin.repository;

import com.example.platform_admin.entity.SchoolMetricSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SchoolMetricSnapshotRepository extends JpaRepository<SchoolMetricSnapshot, Long> {
    List<SchoolMetricSnapshot> findBySchoolId(Long schoolId);
    List<SchoolMetricSnapshot> findBySchoolIdAndSnapshotDateBetween(Long schoolId, LocalDate from, LocalDate to);
    Optional<SchoolMetricSnapshot> findTopBySchoolIdOrderBySnapshotDateDesc(Long schoolId);
}
