package com.hrms.backend.repository;

import com.hrms.backend.entity.ProfessionalTaxSlab;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ProfessionalTaxSlabRepository extends JpaRepository<ProfessionalTaxSlab, Long> {

    List<ProfessionalTaxSlab> findByStateIgnoreCaseOrderByMinSalaryAsc(String state);

    @Query("""
        SELECT s FROM ProfessionalTaxSlab s
        WHERE LOWER(s.state) = LOWER(:state)
          AND s.effectiveFrom <= :asOfDate
          AND (s.effectiveTo IS NULL OR s.effectiveTo >= :asOfDate)
        ORDER BY s.minSalary ASC
    """)
    List<ProfessionalTaxSlab> findEffectiveSlabs(@Param("state") String state, @Param("asOfDate") LocalDate asOfDate);
}