package com.hrms.backend.dto;

import java.math.BigDecimal;
import java.util.List;

public class ReconciliationReportDto {

    private String payrollMonth;
    private int batchVersion;
    private BigDecimal payrollTotalGross;
    private BigDecimal attendanceExpectedGross;
    private BigDecimal totalVariance;
    private boolean balanced;
    private List<EmployeeDiscrepancy> discrepancies;

    public ReconciliationReportDto() {
    }

    public ReconciliationReportDto(
            String payrollMonth,
            int batchVersion,
            BigDecimal payrollTotalGross,
            BigDecimal attendanceExpectedGross,
            BigDecimal totalVariance,
            boolean balanced,
            List<EmployeeDiscrepancy> discrepancies
    ) {
        this.payrollMonth = payrollMonth;
        this.batchVersion = batchVersion;
        this.payrollTotalGross = payrollTotalGross;
        this.attendanceExpectedGross = attendanceExpectedGross;
        this.totalVariance = totalVariance;
        this.balanced = balanced;
        this.discrepancies = discrepancies;
    }

    public String getPayrollMonth() {
        return payrollMonth;
    }

    public void setPayrollMonth(String payrollMonth) {
        this.payrollMonth = payrollMonth;
    }

    public int getBatchVersion() {
        return batchVersion;
    }

    public void setBatchVersion(int batchVersion) {
        this.batchVersion = batchVersion;
    }

    public BigDecimal getPayrollTotalGross() {
        return payrollTotalGross;
    }

    public void setPayrollTotalGross(BigDecimal payrollTotalGross) {
        this.payrollTotalGross = payrollTotalGross;
    }

    public BigDecimal getAttendanceExpectedGross() {
        return attendanceExpectedGross;
    }

    public void setAttendanceExpectedGross(BigDecimal attendanceExpectedGross) {
        this.attendanceExpectedGross = attendanceExpectedGross;
    }

    public BigDecimal getTotalVariance() {
        return totalVariance;
    }

    public void setTotalVariance(BigDecimal totalVariance) {
        this.totalVariance = totalVariance;
    }

    public boolean isBalanced() {
        return balanced;
    }

    public void setBalanced(boolean balanced) {
        this.balanced = balanced;
    }

    public List<EmployeeDiscrepancy> getDiscrepancies() {
        return discrepancies;
    }

    public void setDiscrepancies(List<EmployeeDiscrepancy> discrepancies) {
        this.discrepancies = discrepancies;
    }

    public static class EmployeeDiscrepancy {
        private Long employeeId;
        private String employeeName;
        private BigDecimal payrollGross;
        private BigDecimal attendanceGross;
        private BigDecimal difference;
        private String note;

        public EmployeeDiscrepancy() {
        }

        public EmployeeDiscrepancy(
                Long employeeId,
                String employeeName,
                BigDecimal payrollGross,
                BigDecimal attendanceGross,
                BigDecimal difference,
                String note
        ) {
            this.employeeId = employeeId;
            this.employeeName = employeeName;
            this.payrollGross = payrollGross;
            this.attendanceGross = attendanceGross;
            this.difference = difference;
            this.note = note;
        }

        public Long getEmployeeId() {
            return employeeId;
        }

        public void setEmployeeId(Long employeeId) {
            this.employeeId = employeeId;
        }

        public String getEmployeeName() {
            return employeeName;
        }

        public void setEmployeeName(String employeeName) {
            this.employeeName = employeeName;
        }

        public BigDecimal getPayrollGross() {
            return payrollGross;
        }

        public void setPayrollGross(BigDecimal payrollGross) {
            this.payrollGross = payrollGross;
        }

        public BigDecimal getAttendanceGross() {
            return attendanceGross;
        }

        public void setAttendanceGross(BigDecimal attendanceGross) {
            this.attendanceGross = attendanceGross;
        }

        public BigDecimal getDifference() {
            return difference;
        }

        public void setDifference(BigDecimal difference) {
            this.difference = difference;
        }

        public String getNote() {
            return note;
        }

        public void setNote(String note) {
            this.note = note;
        }
    }
}