
package com.hrms.backend.service;

import com.hrms.backend.entity.SalaryStructure;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SalaryCalculationService {

    public static final double PF_RATE = 0.12;
    public static final double PF_WAGE_CEILING = 15000.0;
    public static final double ESI_RATE = 0.0175;
    public static final double ESI_GROSS_THRESHOLD = 21000.0;

    private static final int CURRENCY_SCALE = 2;
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    // V-28: Convert double to BigDecimal safely
    private BigDecimal toBigDecimal(double value) {
        return BigDecimal.valueOf(value);
    }

    // V-28: Round currency to 2 decimal places
    private BigDecimal roundCurrency(BigDecimal value) {
        return value.setScale(CURRENCY_SCALE, ROUNDING_MODE);
    }

    private double round2(double value) {
        return roundCurrency(toBigDecimal(value)).doubleValue();
    }

    // Gross Salary = Basic + HRA + Allowances
    public double calculateGrossSalary(double basic, double hra, double allowances) {

        BigDecimal safeBasic = toBigDecimal(Math.max(0.0, basic));
        BigDecimal safeHra = toBigDecimal(Math.max(0.0, hra));
        BigDecimal safeAllowances = toBigDecimal(Math.max(0.0, allowances));

        BigDecimal gross = safeBasic
                .add(safeHra)
                .add(safeAllowances);

        return roundCurrency(gross).doubleValue();
    }

    // Net Salary = Gross - Deductions
    public double calculateNetSalary(double grossSalary, double totalDeductions) {

        BigDecimal gross = toBigDecimal(Math.max(0.0, grossSalary));
        BigDecimal deductions = toBigDecimal(Math.max(0.0, totalDeductions));

        BigDecimal net = gross.subtract(deductions);

        if (net.compareTo(BigDecimal.ZERO) < 0) {
            net = BigDecimal.ZERO;
        }

        return roundCurrency(net).doubleValue();
    }

    // PF = 12% of Basic, capped at ₹15,000
    public double calculatePF(double basicSalary) {

        if (basicSalary <= 0.0) {
            return 0.0;
        }

        BigDecimal basic = toBigDecimal(basicSalary);
        BigDecimal ceiling = toBigDecimal(PF_WAGE_CEILING);

        BigDecimal pfWage = basic.min(ceiling);

        BigDecimal pf = pfWage.multiply(toBigDecimal(PF_RATE));

        return roundCurrency(pf).doubleValue();
    }

    // ESI = 1.75% of Gross if Gross is below ₹21,000
    public double calculateESI(double grossSalary) {

        if (grossSalary <= 0.0 || grossSalary >= ESI_GROSS_THRESHOLD) {
            return 0.0;
        }

        BigDecimal gross = toBigDecimal(grossSalary);

        BigDecimal esi = gross.multiply(toBigDecimal(ESI_RATE));

        return roundCurrency(esi).doubleValue();
    }

    // State-wise monthly Professional Tax
    public double calculateProfessionalTax(double grossSalary, String state) {

        if (grossSalary <= 0.0) {
            return 0.0;
        }

        String normalizedState =
                (state == null || state.isBlank())
                        ? "TELANGANA"
                        : state.trim().toUpperCase();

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

            case "KARNATAKA", "KA" ->
                    (grossSalary < 25000.0) ? 0.0 : 200.0;

            case "TAMIL NADU", "TN" -> {
                if (grossSalary <= 21000.0) yield 0.0;
                else if (grossSalary <= 30000.0) yield 135.0;
                else if (grossSalary <= 45000.0) yield 180.0;
                else yield 208.0;
            }

            case "GUJARAT", "GJ" ->
                    (grossSalary < 12000.0) ? 0.0 : 200.0;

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

    // LOP Deduction = (Gross / Working Days) * LOP Days
    public double calculateLopDeduction(
            double grossSalary,
            int lopDays,
            int totalWorkingDays) {

        if (grossSalary <= 0.0 || lopDays <= 0 || totalWorkingDays <= 0) {
            return 0.0;
        }

        int effectiveLop = Math.min(lopDays, totalWorkingDays);

        BigDecimal gross = toBigDecimal(grossSalary);

        BigDecimal dailySalary = gross.divide(
                BigDecimal.valueOf(totalWorkingDays),
                MathContext.DECIMAL128
        );

        BigDecimal lopDeduction = dailySalary.multiply(
                BigDecimal.valueOf(effectiveLop)
        );

        return roundCurrency(lopDeduction).doubleValue();
    }

    // Full salary breakdown
    public Map<String, Object> calculateSalaryBreakdown(
            double basic,
            double hra,
            double allowances,
            double otherDeductions,
            int lopDays,
            int totalWorkingDays,
            String state) {

        double safeBasic = Math.max(0.0, basic);
        double safeHra = Math.max(0.0, hra);
        double safeAllowances = Math.max(0.0, allowances);
        double safeOtherDeductions = Math.max(0.0, otherDeductions);

        double grossSalary =
                calculateGrossSalary(safeBasic, safeHra, safeAllowances);

        double pf = calculatePF(safeBasic);
        double esi = calculateESI(grossSalary);
        double pt = calculateProfessionalTax(grossSalary, state);

        double lopDeduction =
                calculateLopDeduction(grossSalary, lopDays, totalWorkingDays);

        // V-28: Add deductions using BigDecimal
        BigDecimal totalDeductions = toBigDecimal(pf)
                .add(toBigDecimal(esi))
                .add(toBigDecimal(pt))
                .add(toBigDecimal(lopDeduction))
                .add(toBigDecimal(safeOtherDeductions));

        double roundedTotalDeductions =
                roundCurrency(totalDeductions).doubleValue();

        double netSalary =
                calculateNetSalary(grossSalary, roundedTotalDeductions);

        boolean zeroNetPayTriggered =
                (grossSalary - roundedTotalDeductions) <= 0.0
                        && grossSalary > 0.0;

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("basic", round2(safeBasic));
        result.put("hra", round2(safeHra));
        result.put("allowances", round2(safeAllowances));
        result.put("grossSalary", grossSalary);
        result.put("pf", pf);
        result.put("esi", esi);
        result.put("professionalTax", pt);
        result.put("lopDays", Math.max(0, lopDays));
        result.put("lopDeduction", lopDeduction);
        result.put("otherDeductions", round2(safeOtherDeductions));
        result.put("totalDeductions", roundedTotalDeductions);
        result.put("netSalary", netSalary);
        result.put("zeroNetPayTriggered", zeroNetPayTriggered);
        result.put("state",
                (state == null || state.isBlank()) ? "Telangana" : state);

        return result;
    }

    // Calculate salary directly from SalaryStructure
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

            for (Map.Entry<String, Double> entry :
                    structure.getComponents().entrySet()) {

                String key = entry.getKey() == null
                        ? ""
                        : entry.getKey().trim().toLowerCase();

                double val = entry.getValue() == null
                        ? 0.0
                        : Math.max(0.0, entry.getValue());

                if (key.equals("basic")
                        || key.equals("basic salary")
                        || key.equals("basic pay")) {

                    basic += val;

                } else if (key.equals("hra")
                        || key.contains("house rent")) {

                    hra += val;

                } else {
                    allowances += val;
                }
            }
        }

        return calculateSalaryBreakdown(
                basic,
                hra,
                allowances,
                otherDeductions,
                lopDays,
                totalWorkingDays,
                state
        );
    }
}
