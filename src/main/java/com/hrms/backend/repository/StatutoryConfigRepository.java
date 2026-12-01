package com.hrms.backend.repository;

import com.hrms.backend.entity.StatutoryConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface StatutoryConfigRepository extends JpaRepository<StatutoryConfig, Long> {

    @Query("""
        SELECT c FROM StatutoryConfig c
        WHERE c.active = true
          AND c.effectiveFrom <= :asOfDate
          AND (c.effectiveTo IS NULL OR c.effectiveTo >= :asOfDate)
        ORDER BY c.effectiveFrom DESC
        LIMIT 1
    """)
    Optional<StatutoryConfig> findEffectiveConfig(@Param("asOfDate") LocalDate asOfDate);
}