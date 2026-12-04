
package com.hrms.backend.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hrms.backend.entity.ProfessionalTaxSlab;
import com.hrms.backend.entity.StatutoryConfig;
import com.hrms.backend.repository.ProfessionalTaxSlabRepository;
import com.hrms.backend.repository.StatutoryConfigRepository;

@Component
public class StatutoryRulesDataSeeder implements CommandLineRunner {

    private final StatutoryConfigRepository configRepository;
    private final ProfessionalTaxSlabRepository ptSlabRepository;

    public StatutoryRulesDataSeeder(
            StatutoryConfigRepository configRepository,
            ProfessionalTaxSlabRepository ptSlabRepository) {
        this.configRepository = configRepository;
        this.ptSlabRepository = ptSlabRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {

        seedStatutoryConfig();
        seedProfessionalTaxSlabs();
    }

    private void seedStatutoryConfig() {

        if (configRepository.count() > 0) {
            return;
        }

        StatutoryConfig historical = new StatutoryConfig();
        historical.setPfPercent(new BigDecimal("12.00"));
        historical.setPfWageCeiling(new BigDecimal("15000.00"));
        historical.setEsiPercent(new BigDecimal("0.75"));
        historical.setEsiGrossThreshold(new BigDecimal("21000.00"));
        historical.setEffectiveFrom(LocalDate.of(2020, 1, 1));
        historical.setEffectiveTo(LocalDate.of(2026, 9, 16));
        historical.setActive(true);

        StatutoryConfig current = new StatutoryConfig();
        current.setPfPercent(new BigDecimal("12.00"));
        current.setPfWageCeiling(new BigDecimal("25000.00"));
        current.setEsiPercent(new BigDecimal("0.75"));
        current.setEsiGrossThreshold(new BigDecimal("21000.00"));
        current.setEffectiveFrom(LocalDate.of(2026, 9, 17));
        current.setEffectiveTo(null);
        current.setActive(true);

        configRepository.saveAll(List.of(historical, current));
    }

    private void seedProfessionalTaxSlabs() {

        seedState("Telangana", "2020-01-01", new String[][]{
                {"0", "15000", "0"},
                {"15001", "20000", "150"},
                {"20001", null, "200"}
        });

        seedState("Andhra Pradesh", "2020-01-01", new String[][]{
                {"0", "15000", "0"},
                {"15001", "20000", "150"},
                {"20001", null, "200"}
        });

        seedState("Maharashtra", "2020-01-01", new String[][]{
                {"0", "7500", "0"},
                {"7501", "10000", "175"},
                {"10001", null, "200"}
        });

        seedState("Karnataka", "2025-04-01", new String[][]{
                {"0", "24999", "0"},
                {"25000", null, "200"}
        });

        seedState("Gujarat", "2022-04-01", new String[][]{
                {"0", "12000", "0"},
                {"12001", null, "200"}
        });

        seedState("West Bengal", "2020-01-01", new String[][]{
                {"0", "10000", "0"},
                {"10001", "15000", "110"},
                {"15001", "25000", "130"},
                {"25001", "40000", "150"},
                {"40001", null, "200"}
        });

        seedState("Tamil Nadu", "2025-01-01", new String[][]{
                {"0", "3500", "0"},
                {"3501", "5000", "30"},
                {"5001", "7500", "71"},
                {"7501", "10000", "155"},
                {"10001", "12500", "171"},
                {"12501", null, "208"}
        });
    }

    private void seedState(
            String state,
            String effectiveDate,
            String[][] slabs) {

        if (!ptSlabRepository
                .findByStateIgnoreCaseOrderByMinSalaryAsc(state)
                .isEmpty()) {
            return;
        }

        LocalDate effectiveFrom = LocalDate.parse(effectiveDate);

        List<ProfessionalTaxSlab> records = new java.util.ArrayList<>();

        for (String[] slabData : slabs) {
            ProfessionalTaxSlab slab = new ProfessionalTaxSlab();

            slab.setState(state);
            slab.setMinSalary(new BigDecimal(slabData[0]));

            slab.setMaxSalary(
                    slabData[1] == null
                            ? null
                            : new BigDecimal(slabData[1])
            );

            slab.setMonthlyTax(new BigDecimal(slabData[2]));
            slab.setEffectiveFrom(effectiveFrom);
            slab.setEffectiveTo(null);

            records.add(slab);
        }

        ptSlabRepository.saveAll(records);
    }
}
