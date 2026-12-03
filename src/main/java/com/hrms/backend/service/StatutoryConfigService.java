package com.hrms.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrms.backend.entity.ProfessionalTaxSlab;
import com.hrms.backend.entity.StatutoryConfig;
import com.hrms.backend.repository.ProfessionalTaxSlabRepository;
import com.hrms.backend.repository.StatutoryConfigRepository;

@Service
public class StatutoryConfigService {

    private final StatutoryConfigRepository configRepository;
    private final ProfessionalTaxSlabRepository ptSlabRepository;

    public StatutoryConfigService(
            StatutoryConfigRepository configRepository,
            ProfessionalTaxSlabRepository ptSlabRepository
    ) {
        this.configRepository = configRepository;
        this.ptSlabRepository = ptSlabRepository;
    }

    public StatutoryConfig getActiveConfig(LocalDate asOfDate) {
        return configRepository.findEffectiveConfig(asOfDate != null ? asOfDate : LocalDate.now())
                .orElseGet(() -> {
                    StatutoryConfig defaults = new StatutoryConfig();
                    defaults.setPfPercent(new BigDecimal("12.00"));
                    defaults.setPfWageCeiling(new BigDecimal("15000.00"));
                    defaults.setEsiPercent(new BigDecimal("1.75"));
                    defaults.setEsiGrossThreshold(new BigDecimal("21000.00"));
                    defaults.setEffectiveFrom(LocalDate.of(2020, 1, 1));
                    defaults.setActive(true);
                    return defaults;
                });
    }

    @Transactional
    public StatutoryConfig saveConfig(StatutoryConfig incoming) {
        if (incoming.getEffectiveFrom() == null) {
            incoming.setEffectiveFrom(LocalDate.now());
        }
        incoming.setActive(true);
        return configRepository.save(incoming);
    }

    public List<ProfessionalTaxSlab> getSlabsByState(String state) {
        return (state == null || state.isBlank())
                ? ptSlabRepository.findAll()
                : ptSlabRepository.findByStateIgnoreCaseOrderByMinSalaryAsc(state);
    }

    @Transactional
    public ProfessionalTaxSlab saveSlab(ProfessionalTaxSlab slab) {
        if (slab.getEffectiveFrom() == null) {
            slab.setEffectiveFrom(LocalDate.now());
        }
        validateNoOverlap(slab);
        return ptSlabRepository.save(slab);
    }

    @Transactional
    public ProfessionalTaxSlab updateSlab(Long id, ProfessionalTaxSlab updated) {
        ProfessionalTaxSlab existing = ptSlabRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("PT Slab not found: " + id));
        updated.setId(existing.getId());
        if (updated.getEffectiveFrom() == null) {
            updated.setEffectiveFrom(existing.getEffectiveFrom());
        }
        validateNoOverlap(updated);
        return ptSlabRepository.save(updated);
    }

    @Transactional
    public void deleteSlab(Long id) {
        ptSlabRepository.deleteById(id);
    }

    private void validateNoOverlap(ProfessionalTaxSlab candidate) {
        List<ProfessionalTaxSlab> existingSlabs =
                ptSlabRepository.findByStateIgnoreCaseOrderByMinSalaryAsc(candidate.getState());

        BigDecimal candMax = candidate.getMaxSalary() != null
                ? candidate.getMaxSalary()
                : new BigDecimal("999999999");

        for (ProfessionalTaxSlab other : existingSlabs) {
            if (candidate.getId() != null && candidate.getId().equals(other.getId())) {
                continue;
            }
            BigDecimal otherMax = other.getMaxSalary() != null
                    ? other.getMaxSalary()
                    : new BigDecimal("999999999");

            boolean overlaps = candidate.getMinSalary().compareTo(otherMax) <= 0
                    && other.getMinSalary().compareTo(candMax) <= 0;

            if (overlaps) {
                throw new IllegalArgumentException(
                        "PT slab overlaps with existing slab ID " + other.getId() + " for state " + candidate.getState());
            }
        }
    }
}