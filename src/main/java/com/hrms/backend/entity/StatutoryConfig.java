package com.hrms.backend.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "statutory_config")
public class StatutoryConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pf_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal pfPercent;

    @Column(name = "pf_wage_ceiling", precision = 12, scale = 2)
    private BigDecimal pfWageCeiling;

    @Column(name = "esi_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal esiPercent;

    @Column(name = "esi_gross_threshold", nullable = false, precision = 12, scale = 2)
    private BigDecimal esiGrossThreshold;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(nullable = false)
    private boolean active = true;

    public StatutoryConfig() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public BigDecimal getPfPercent() {
        return pfPercent;
    }

    public void setPfPercent(BigDecimal pfPercent) {
        this.pfPercent = pfPercent;
    }

    public BigDecimal getPfWageCeiling() {
        return pfWageCeiling;
    }

    public void setPfWageCeiling(BigDecimal pfWageCeiling) {
        this.pfWageCeiling = pfWageCeiling;
    }

    public BigDecimal getEsiPercent() {
        return esiPercent;
    }

    public void setEsiPercent(BigDecimal esiPercent) {
        this.esiPercent = esiPercent;
    }

    public BigDecimal getEsiGrossThreshold() {
        return esiGrossThreshold;
    }

    public void setEsiGrossThreshold(BigDecimal esiGrossThreshold) {
        this.esiGrossThreshold = esiGrossThreshold;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public void setEffectiveTo(LocalDate effectiveTo) {
        this.effectiveTo = effectiveTo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}