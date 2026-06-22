package com.example.platform_admin.repository;

import com.example.platform_admin.entity.SchoolProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolProductRepository extends JpaRepository<SchoolProduct, Long> {
    List<SchoolProduct> findBySchoolId(Long schoolId);
    List<SchoolProduct> findBySchoolIdAndIsActive(Long schoolId, Boolean isActive);
}
