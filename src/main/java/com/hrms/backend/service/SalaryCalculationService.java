package com.hrms.backend.service;

import com.hrms.backend.entity.ProfessionalTaxSlab;
import com.hrms.backend.entity.SalaryStructure;
import com.hrms.backend.entity.StatutoryConfig;
import com.hrms.backend.repository.ProfessionalTaxSlabRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SalaryCalculationService {

    public static final double PF_RATE = 0.12;
    public static final double PF_WAGE_CEILING = 15000.0;
    public static final double ESI_RATE = 0.0175;
    public static final double ESI_GROSS_THRESHOLD = 21000.0;

    private final DynamicFormulaEngine formulaEngine;
    private final ArrearsCalculationService arrearsCalculationService;
    private final StatutoryConfigService statutoryConfigService;
    private final ProfessionalTaxSlabRepository ptSlabRepository;

    // Preserved for standalone JUnit tests (e.g., Varma's V-24 tests)
    public SalaryCalculationService() {
        this.formulaEngine = new DynamicFormulaEngine();
        this.arrearsCalculationService = new ArrearsCalculationService();
        this.statutoryConfigService = null;
        this.ptSlabRepository = null;
    }

    @Autowired
    public SalaryCalculationService(
            DynamicFormulaEngine formulaEngine,
            ArrearsCalculationService arrearsCalculationService,
            StatutoryConfigService statutoryConfigService,
            ProfessionalTaxSlabRepository ptSlabRepository
    ) {
        this.formulaEngine = formulaEngine;
        this.arrearsCalculationService = arrearsCalculationService;
        this.statutoryConfigService = statutoryConfigService;
        this.ptSlabRepository = ptSlabRepository;
    }

    // Task N-16: Gross Salary = Basic + HRA + Allowances
    public double calculateGrossSalary(double basic, double hra, double allowances) {
        double safeBasic = Math.max(0.0, basic);
        double safeHra = Math.max(0.0, hra);
        double safeAllowances = Math.max(0.0, allowances);
        return round2(safeBasic + safeHra + safeAllowances);
    }

    // Tasks N-16 & N-17: Net Salary = Gross - Deductions, clamped to 0.0
    public double calculateNetSalary(double grossSalary, double totalDeductions) {
        double net = Math.max(0.0, grossSalary) - Math.max(0.0, totalDeductions);
        return round2(Math.max(0.0, net));
    }

    // Tasks N-17 & N-27: PF using live DB StatutoryConfig (falls back to 12% & ₹15,000 ceiling)
    public double calculatePF(double basicSalary) {
        if (basicSalary <= 0.0) {
            return 0.0;
        }
        double pfRate = PF_RATE;
        double ceiling = PF_WAGE_CEILING;

        if (statutoryConfigService != null) {
            StatutoryConfig cfg = statutoryConfigService.getActiveConfig(LocalDate.now());
            if (cfg != null) {
                if (cfg.getPfPercent() != null) {
                    pfRate = cfg.getPfPercent().doubleValue() / 100.0;
                }
                if (cfg.getPfWageCeiling() != null && cfg.getPfWageCeiling().doubleValue() > 0) {
                    ceiling = cfg.getPfWageCeiling().doubleValue();
                }
            }
        }

        double pfWage = Math.min(basicSalary, ceiling);
        return round2(pfWage * pfRate);
    }

    // Tasks N-17 & N-27: ESI using live DB StatutoryConfig (falls back to 1.75% if Gross < ₹21,000)
    public double calculateESI(double grossSalary) {
        if (grossSalary <= 0.0) {
            return 0.0;
        }
        double esiRate = ESI_RATE;
        double threshold = ESI_GROSS_THRESHOLD;

        if (statutoryConfigService != null) {
            StatutoryConfig cfg = statutoryConfigService.getActiveConfig(LocalDate.now());
            if (cfg != null) {
                if (cfg.getEsiPercent() != null) {
                    esiRate = cfg.getEsiPercent().doubleValue() / 100.0;
                }
                if (cfg.getEsiGrossThreshold() != null && cfg.getEsiGrossThreshold().doubleValue() > 0) {
                    threshold = cfg.getEsiGrossThreshold().doubleValue();
                }
            }
        }

        if (grossSalary >= threshold) {
            return 0.0;
        }
        return round2(grossSalary * esiRate);
    }

    // Tasks N-17 & N-27: Reads effective DB PT slabs first; falls back to default Indian state slabs
    public double calculateProfessionalTax(double grossSalary, String state) {
        if (grossSalary <= 0.0) {
            return 0.0;
        }
        String effectiveState = (state == null || state.isBlank()) ? "Telangana" : state.trim();

        if (ptSlabRepository != null) {
            List<ProfessionalTaxSlab> dbSlabs = ptSlabRepository.findEffectiveSlabs(effectiveState, LocalDate.now());
            if (dbSlabs != null && !dbSlabs.isEmpty()) {
                BigDecimal grossBd = BigDecimal.valueOf(grossSalary);
                for (ProfessionalTaxSlab slab : dbSlabs) {
                    boolean aboveMin = grossBd.compareTo(slab.getMinSalary()) >= 0;
                    boolean belowMax = slab.getMaxSalary() == null || grossBd.compareTo(slab.getMaxSalary()) <= 0;
                    if (aboveMin && belowMax) {
                        return round2(slab.getMonthlyTax().doubleValue());
                    }
                }
                return 0.0;
            }
        }

        String normalizedState = effectiveState.toUpperCase();
        return switch (normalizedState) {
            case "TELANGANA", "ANDHRA PRADESH", "AP", "TS" -> {
                if (grossSalary <= 15000.0) yield 0.0;
                else if (grossSalary <= 20000.0) yield 150.0;
                else yield 200.0;
            }
            case "MAHARASHTRA", "MH" -> {
                if (grossSalary <= 7500.0) yield 0.0;
                else if (grossSalary <= 10000.0) yield 175.0;
                else yield 200.0;
            }
            case "KARNATAKA", "KA" -> (grossSalary < 25000.0) ? 0.0 : 200.0;
            case "TAMIL NADU", "TN" -> {
                if (grossSalary <= 21000.0) yield 0.0;
                else if (grossSalary <= 30000.0) yield 135.0;
                else if (grossSalary <= 45000.0) yield 180.0;
                else yield 208.0;
            }
            case "GUJARAT", "GJ" -> (grossSalary < 12000.0) ? 0.0 : 200.0;
            case "WEST BENGAL", "WB" -> {
                if (grossSalary <= 10000.0) yield 0.0;
                else if (grossSalary <= 15000.0) yield 110.0;
                else if (grossSalary <= 25000.0) yield 130.0;
                else if (grossSalary <= 40000.0) yield 150.0;
                else yield 200.0;
            }
            default -> (grossSalary <= 15000.0) ? 0.0 : 200.0;
        };
    }

    // Task N-21: Evaluate dynamic salary formula (e.g., "Basic * 0.40")
    public double evaluateFormulaComponent(String formulaString, double fixedAmount, Map<String, Double> contextVars) {
        Map<String, BigDecimal> bdVars = new LinkedHashMap<>();
        if (contextVars != null) {
            contextVars.forEach((k, v) -> bdVars.put(k, BigDecimal.valueOf(v != null ? v : 0.0)));
        }
        return formulaEngine.evaluate(formulaString, BigDecimal.valueOf(fixedAmount), bdVars).doubleValue();
    }

    // Task N-22: Mid-month revision arrears
    public double calculateMidMonthArrears(
            YearMonth payrollMonth,
            LocalDate revisionEffectiveDate,
            double oldMonthlyGross,
            double newMonthlyGross
    ) {
        return arrearsCalculationService.calculateMidMonthArrears(
                payrollMonth,
                revisionEffectiveDate,
                BigDecimal.valueOf(oldMonthlyGross),
                BigDecimal.valueOf(newMonthlyGross)
        ).doubleValue();
    }

    // LOP Deduction = (Gross / Total Working Days) * LOP Days
    public double calculateLopDeduction(double grossSalary, int lopDays, int totalWorkingDays) {
        if (grossSalary <= 0.0 || lopDays <= 0 || totalWorkingDays <= 0) {
            return 0.0;
        }
        double effectiveLop = Math.min(lopDays, totalWorkingDays);
        return round2((grossSalary / totalWorkingDays) * effectiveLop);
    }

    // Full breakdown from raw salary amounts (used by N-20, V-23, T-17)
    public Map<String, Object> calculateSalaryBreakdown(
            double basic,
            double hra,
            double allowances,
            double otherDeductions,
            int lopDays,
            int totalWorkingDays,
            String state) {
        return calculateSalaryBreakdownWithArrears(
                basic, hra, allowances, 0.0, otherDeductions, lopDays, totalWorkingDays, state);
    }

    // Task N-22: Breakdown including mid-month arrears
    public Map<String, Object> calculateSalaryBreakdownWithArrears(
            double basic,
            double hra,
            double allowances,
            double arrears,
            double otherDeductions,
            int lopDays,
            int totalWorkingDays,
            String state) {

        double safeBasic = Math.max(0.0, basic);
        double safeHra = Math.max(0.0, hra);
        double safeAllowances = Math.max(0.0, allowances);
        double safeArrears = Math.max(0.0, arrears);
        double safeOtherDeductions = Math.max(0.0, otherDeductions);

        double grossSalary = round2(calculateGrossSalary(safeBasic, safeHra, safeAllowances) + safeArrears);
        double pf = calculatePF(safeBasic);
        double esi = calculateESI(grossSalary);
        double pt = calculateProfessionalTax(grossSalary, state);
        double lopDeduction = calculateLopDeduction(grossSalary, lopDays, totalWorkingDays);

        double totalDeductions = round2(pf + esi + pt + lopDeduction + safeOtherDeductions);
        double netSalary = calculateNetSalary(grossSalary, totalDeductions);
        boolean zeroNetPayTriggered = (grossSalary - totalDeductions) <= 0.0 && grossSalary > 0.0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("basic", round2(safeBasic));
        result.put("hra", round2(safeHra));
        result.put("allowances", round2(safeAllowances));
        result.put("arrears", round2(safeArrears));
        result.put("grossSalary", grossSalary);
        result.put("pf", pf);
        result.put("esi", esi);
        result.put("professionalTax", pt);
        result.put("lopDays", Math.max(0, lopDays));
        result.put("lopDeduction", lopDeduction);
        result.put("otherDeductions", round2(safeOtherDeductions));
        result.put("totalDeductions", totalDeductions);
        result.put("netSalary", netSalary);
        result.put("zeroNetPayTriggered", zeroNetPayTriggered);
        result.put("state", (state == null || state.isBlank()) ? "Telangana" : state);
        return result;
    }

    // Reads components directly from SalaryStructure
    public Map<String, Object> calculateFromStructure(
            SalaryStructure structure,
            int lopDays,
            int totalWorkingDays,
            double otherDeductions,
            String state) {

        double basic = 0.0;
        double hra = 0.0;
        double allowances = 0.0;

        if (structure != null && structure.getComponents() != null) {
            for (Map.Entry<String, Double> entry : structure.getComponents().entrySet()) {
                String key = entry.getKey() == null ? "" : entry.getKey().trim().toLowerCase();
                double val = entry.getValue() == null ? 0.0 : Math.max(0.0, entry.getValue());

                if (key.equals("basic") || key.equals("basic salary") || key.equals("basic pay")) {
                    basic += val;
                } else if (key.equals("hra") || key.contains("house rent")) {
                    hra += val;
                } else {
                    allowances += val;
                }
            }
        }

        return calculateSalaryBreakdown(basic, hra, allowances, otherDeductions, lopDays, totalWorkingDays, state);
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}