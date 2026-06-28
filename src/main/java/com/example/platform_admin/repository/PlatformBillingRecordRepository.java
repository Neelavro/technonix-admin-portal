package com.example.platform_admin.repository;

import com.example.platform_admin.entity.PlatformBillingRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PlatformBillingRecordRepository extends JpaRepository<PlatformBillingRecord, Long> {
    List<PlatformBillingRecord> findBySchoolId(Long schoolId);
    List<PlatformBillingRecord> findByStatus(String status);
    List<PlatformBillingRecord> findBySchoolIdAndStatus(Long schoolId, String status);
    List<PlatformBillingRecord> findByPeriodStartBetween(LocalDate from, LocalDate to);
    List<PlatformBillingRecord> findByPeriodStart(LocalDate periodStart);
    List<PlatformBillingRecord> findBySchoolIdOrderByPeriodStartDesc(Long schoolId);
    Optional<PlatformBillingRecord> findBySchoolIdAndPeriodStartAndPeriodEnd(
            Long schoolId, LocalDate periodStart, LocalDate periodEnd);

    /**
     * Search billing records with optional period filter and school-name
     * search, sorted by outstanding (totalAmount - paidAmount) descending.
     *
     * statusMode: "OUTSTANDING" (paid < total), "SETTLED" (paid >= total), or null for all.
     */
    @Query("""
        SELECT b FROM PlatformBillingRecord b
        WHERE (:periodStart IS NULL OR b.periodStart = :periodStart)
          AND (:periodEnd   IS NULL OR b.periodEnd   = :periodEnd)
          AND (:nameQuery   IS NULL OR LOWER(b.schoolName) LIKE LOWER(CONCAT('%', :nameQuery, '%')))
          AND (
                :statusMode IS NULL
             OR (:statusMode = 'OUTSTANDING' AND COALESCE(b.paidAmount, 0) < COALESCE(b.totalAmount, 0))
             OR (:statusMode = 'SETTLED'     AND COALESCE(b.paidAmount, 0) >= COALESCE(b.totalAmount, 0)
                                              AND COALESCE(b.totalAmount, 0) > 0)
          )
        ORDER BY (COALESCE(b.totalAmount, 0) - COALESCE(b.paidAmount, 0)) DESC, b.periodStart DESC
    """)
    Page<PlatformBillingRecord> search(
            @Param("periodStart") LocalDate periodStart,
            @Param("periodEnd")   LocalDate periodEnd,
            @Param("nameQuery")   String nameQuery,
            @Param("statusMode")  String statusMode,
            Pageable pageable);
}
