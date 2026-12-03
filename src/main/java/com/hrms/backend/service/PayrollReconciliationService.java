package com.hrms.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.hrms.backend.dto.ReconciliationReportDto;
import com.hrms.backend.dto.ReconciliationReportDto.EmployeeDiscrepancy;

@Service
public class PayrollReconciliationService {

    private final JdbcTemplate jdbcTemplate;

    public PayrollReconciliationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ReconciliationReportDto reconcileMonth(String payrollMonth) {
        String sql = """
            SELECT p.employee_id,
                   COALESCE(p.employee_name, 'Employee #' || p.employee_id) AS emp_name,
                   COALESCE(p.gross_salary, 0) AS payroll_gross,
                   COALESCE(p.lop_deduction, 0) AS lop_deduction,
                   COALESCE(ss.total_earnings, 0) AS structure_gross,
                   COALESCE(pb.version, 1) AS batch_version
            FROM payroll p
            LEFT JOIN employees e ON e.id = p.employee_id
            LEFT JOIN salary_structure ss ON ss.designation = e.designation
            LEFT JOIN payroll_batches pb ON pb.id = p.batch_id
            WHERE p.payroll_month = ?
        """;

        List<EmployeeDiscrepancy> discrepancies = new ArrayList<>();
        final BigDecimal[] totalPayroll = {BigDecimal.ZERO};
        final BigDecimal[] totalExpected = {BigDecimal.ZERO};
        final int[] versionHolder = {1};

        jdbcTemplate.query(sql, rs -> {
            versionHolder[0] = rs.getInt("batch_version");
            Long empId = rs.getLong("employee_id");
            String empName = rs.getString("emp_name");
            BigDecimal payrollGross = rs.getBigDecimal("payroll_gross").setScale(2, RoundingMode.HALF_UP);
            BigDecimal lopDeduction = rs.getBigDecimal("lop_deduction").setScale(2, RoundingMode.HALF_UP);
            BigDecimal structureGross = rs.getBigDecimal("structure_gross").setScale(2, RoundingMode.HALF_UP);

            BigDecimal effectivePayrollGross = payrollGross.subtract(lopDeduction).max(BigDecimal.ZERO);
            BigDecimal expectedGross = structureGross.subtract(lopDeduction).max(BigDecimal.ZERO);

            totalPayroll[0] = totalPayroll[0].add(effectivePayrollGross);
            totalExpected[0] = totalExpected[0].add(expectedGross);

            BigDecimal diff = effectivePayrollGross.subtract(expectedGross);
            if (diff.abs().compareTo(new BigDecimal("1.00")) > 0) {
                discrepancies.add(new EmployeeDiscrepancy(
                        empId,
                        empName,
                        effectivePayrollGross,
                        expectedGross,
                        diff,
                        "Payroll gross differs from salary structure / attendance-adjusted gross"
                ));
            }
        }, payrollMonth);

        BigDecimal variance = totalPayroll[0].subtract(totalExpected[0]).setScale(2, RoundingMode.HALF_UP);

        return new ReconciliationReportDto(
                payrollMonth,
                versionHolder[0],
                totalPayroll[0].setScale(2, RoundingMode.HALF_UP),
                totalExpected[0].setScale(2, RoundingMode.HALF_UP),
                variance,
                discrepancies.isEmpty(),
                discrepancies
        );
    }
}