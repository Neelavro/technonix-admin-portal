package com.example.platform_admin.repository;

import com.example.platform_admin.entity.SchoolCredential;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchoolCredentialRepository extends JpaRepository<SchoolCredential, Long> {
    List<SchoolCredential> findBySchoolId(Long schoolId);
    Optional<SchoolCredential> findBySchoolIdAndService(Long schoolId, String service);
}
