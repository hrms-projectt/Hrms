package com.hrms.backend.service;

import com.hrms.backend.entity.*;
import com.hrms.backend.exception.PayrollValidationException;
import com.hrms.backend.repository.*;
import com.hrms.backend.service.PayrollBulkInsertService.PayrollItemRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class PayrollProcessingService {

    private record BreakdownEntry(Map<String, Object> values) {}

    public record PayrollRecordItem(
            Long id,
            Long employeeId,
            String employeeName,
            Double grossSalary,
            Double totalDeductions,
            Double netSalary
    ) {}

    public record PayrollErrorItem(
            Long employeeId,
            String employeeName,
            String errorCode,
            String reason
    ) {}

    private final EmployeeRepository employeeRepository;
    private final SalaryStructureRepository structureRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PayrollRepository payrollRepository;
    private final PayrollBatchRepository payrollBatchRepository;
    private final PayrollBatchService payrollBatchService;
    private final SalaryCalculationService salaryCalculationService;
    private final PayrollValidationService payrollValidationService;
    private final PayrollBulkInsertService payrollBulkInsertService;
    private final SalaryRevisionRepository salaryRevisionRepository;
    private final ArrearsCalculationService arrearsCalculationService;

    public PayrollProcessingService(
            EmployeeRepository employeeRepository,
            SalaryStructureRepository structureRepository,
            LeaveRequestRepository leaveRequestRepository,
            PayrollRepository payrollRepository,
            PayrollBatchRepository payrollBatchRepository,
            PayrollBatchService payrollBatchService,
            SalaryCalculationService salaryCalculationService,
            PayrollValidationService payrollValidationService,
            PayrollBulkInsertService payrollBulkInsertService,
            SalaryRevisionRepository salaryRevisionRepository,
            ArrearsCalculationService arrearsCalculationService
    ) {
        this.employeeRepository = employeeRepository;
        this.structureRepository = structureRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.payrollRepository = payrollRepository;
        this.payrollBatchRepository = payrollBatchRepository;
        this.payrollBatchService = payrollBatchService;
        this.salaryCalculationService = salaryCalculationService;
        this.payrollValidationService = payrollValidationService;
        this.payrollBulkInsertService = payrollBulkInsertService;
        this.salaryRevisionRepository = salaryRevisionRepository;
        this.arrearsCalculationService = arrearsCalculationService;
    }

    @Transactional
    public List<Payroll> processMonthlyPayroll(String monthStr) {
        processMonthlyPayrollWithSummary(monthStr);
        return payrollRepository.findByPayrollMonth(monthStr);
    }

    @Transactional
    public Map<String, Object> processMonthlyPayrollWithSummary(String monthStr) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(monthStr);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid payroll month. Expected YYYY-MM.");
        }

        // Assert month is not LOCKED and create next versioned batch (v1 -> v2)
        PayrollBatch batch = payrollBatchService.createNextVersionBatch(monthStr, "SYSTEM");

        // Prevent duplicate payroll rows when re-running the same unlocked month (updated in Commit 2 / N-31)
        List<Payroll> existingForMonth = payrollRepository.findByPayrollMonth(monthStr);
        if (!existingForMonth.isEmpty()) {
            payrollRepository.deleteAll(existingForMonth);
            payrollRepository.flush();
        }

        LocalDate startOfMonth = ym.atDay(1);
        LocalDate endOfMonth = ym.atEndOfMonth();
        int workingDaysInMonth = 26;

        List<Employee> employees = employeeRepository.findAll();
        List<SalaryStructure> allStructures = structureRepository.findAll();
        SalaryStructure fallbackStructure = allStructures.isEmpty() ? null : allStructures.get(0);

        // N-30: Fetch all mid-month salary revisions for this payroll month in one query
        Map<Long, List<SalaryRevision>> revisionsByEmployee = new HashMap<>();
        for (SalaryRevision rev : salaryRevisionRepository
                .findByEffectiveDateBetweenOrderByEffectiveDateAsc(startOfMonth, endOfMonth)) {
            revisionsByEmployee
                    .computeIfAbsent(rev.getEmployeeId(), k -> new ArrayList<>())
                    .add(rev);
        }

        List<Payroll> payrollHeaders = new ArrayList<>();
        List<BreakdownEntry> breakdowns = new ArrayList<>();
        List<PayrollErrorItem> errors = new ArrayList<>();

        double batchTotalGross = 0.0;
        double batchTotalDeductions = 0.0;
        double batchTotalNet = 0.0;

        for (Employee emp : employees) {
            if (emp.getStatus() != null && !"ACTIVE".equalsIgnoreCase(emp.getStatus())) {
                continue;
            }

            List<LeaveRequest> approvedLeaves = leaveRequestRepository
                    .findByEmployeeIdAndStatusAndStartDateGreaterThanEqualAndEndDateLessThanEqual(
                            emp.getId(), "APPROVED", startOfMonth, endOfMonth);

            int lopDays = (int) Math.round(approvedLeaves.stream()
                    .filter(l -> "UNPAID".equalsIgnoreCase(l.getLeaveType()))
                    .mapToDouble(LeaveRequest::getTotalDays)
                    .sum());

            try {
                payrollValidationService.validateEmployeeForPayroll(
                        emp.getId(),
                        emp.getBankAccountNumber(),
                        emp.getPanNumber(),
                        lopDays,
                        workingDaysInMonth
                );
            } catch (PayrollValidationException ex) {
                errors.add(new PayrollErrorItem(
                        emp.getId(),
                        emp.getFullName(),
                        ex.getErrorCode(),
                        ex.getMessage()
                ));
                continue;
            }

            SalaryStructure matchedStructure = allStructures.stream()
                    .filter(s -> s.getDesignation() != null
                            && emp.getDesignation() != null
                            && s.getDesignation().equalsIgnoreCase(emp.getDesignation()))
                    .findFirst()
                    .orElse(fallbackStructure);

            // N-30: Auto-calculate mid-month revision arrears
            BigDecimal arrearsAmount = BigDecimal.ZERO;
            for (SalaryRevision rev : revisionsByEmployee.getOrDefault(emp.getId(), List.of())) {
                arrearsAmount = arrearsAmount.add(
                        arrearsCalculationService.calculateMidMonthArrears(
                                ym, rev.getEffectiveDate(), rev.getOldMonthlyGross(), rev.getNewMonthlyGross()
                        )
                );
            }
            double arrears = arrearsAmount.setScale(2, RoundingMode.HALF_UP).doubleValue();

            Map<String, Object> calc;
            if (matchedStructure != null && matchedStructure.getComponents() != null
                    && !matchedStructure.getComponents().isEmpty()) {
                calc = salaryCalculationService.calculateFromStructureWithArrears(
                        matchedStructure, arrears, lopDays, workingDaysInMonth, 0.0, emp.getState(), endOfMonth);
            } else {
                calc = salaryCalculationService.calculateSalaryBreakdownWithArrears(
                        15000.0, 6000.0, 4000.0, arrears, 0.0, lopDays, workingDaysInMonth, emp.getState());
            }

            double gross = round2(((Number) calc.get("grossSalary")).doubleValue());
            double totalDeductions = round2(((Number) calc.get("totalDeductions")).doubleValue());
            double lopDeduction = round2(((Number) calc.get("lopDeduction")).doubleValue());
            double net = round2(((Number) calc.get("netSalary")).doubleValue());

            Payroll payroll = new Payroll();
            payroll.setBatchId(batch.getId());
            payroll.setEmployeeId(emp.getId());
            payroll.setEmployeeName(emp.getFullName());
            payroll.setPayrollMonth(monthStr);
            payroll.setStatus("Draft");
            payroll.setGrossSalary(gross);
            payroll.setLopDeduction(lopDeduction);
            payroll.setTotalDeductions(totalDeductions);
            payroll.setNetSalary(net);

            payrollHeaders.add(payroll);
            breakdowns.add(new BreakdownEntry(calc));

            batchTotalGross += gross;
            batchTotalDeductions += totalDeductions;
            batchTotalNet += net;
        }

        List<Payroll> savedPayrolls = payrollRepository.saveAllAndFlush(payrollHeaders);

        List<PayrollItemRow> itemRows = new ArrayList<>();
        for (int i = 0; i < savedPayrolls.size(); i++) {
            Long payrollId = savedPayrolls.get(i).getId();
            Map<String, Object> calc = breakdowns.get(i).values();

            addRowIfPositive(itemRows, payrollId, "Basic", "EARNING", calc.get("basic"));
            addRowIfPositive(itemRows, payrollId, "HRA", "EARNING", calc.get("hra"));
            addRowIfPositive(itemRows, payrollId, "Allowances", "EARNING", calc.get("allowances"));
            addRowIfPositive(itemRows, payrollId, "Arrears", "EARNING", calc.get("arrears"));
            addRowIfPositive(itemRows, payrollId, "PF", "DEDUCTION", calc.get("pf"));
            addRowIfPositive(itemRows, payrollId, "ESI", "DEDUCTION", calc.get("esi"));
            addRowIfPositive(itemRows, payrollId, "Professional Tax", "DEDUCTION", calc.get("professionalTax"));
            addRowIfPositive(itemRows, payrollId, "Loss of Pay (LOP)", "DEDUCTION", calc.get("lopDeduction"));
        }
        payrollBulkInsertService.batchInsertPayrollItems(itemRows);

        double finalGross = round2(batchTotalGross);
        double finalDeductions = round2(batchTotalDeductions);
        double finalNet = round2(batchTotalNet);

        batch.setTotalEmployees(savedPayrolls.size());
        batch.setTotalGross(finalGross);
        batch.setTotalDeductions(finalDeductions);
        batch.setTotalNet(finalNet);
        payrollBatchRepository.save(batch);

        List<PayrollRecordItem> recordSummaries = new ArrayList<>();
        for (Payroll p : savedPayrolls) {
            recordSummaries.add(new PayrollRecordItem(
                    p.getId(),
                    p.getEmployeeId(),
                    p.getEmployeeName(),
                    p.getGrossSalary(),
                    p.getTotalDeductions(),
                    p.getNetSalary()
            ));
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Payroll processed");
        response.put("batchId", batch.getId());
        response.put("batchVersion", batch.getVersion());
        response.put("totalEmployeesProcessed", savedPayrolls.size());
        response.put("totalGross", finalGross);
        response.put("totalDeductions", finalDeductions);
        response.put("totalNet", finalNet);
        response.put("records", recordSummaries);
        response.put("errors", errors);
        return response;
    }

    private void addRowIfPositive(List<PayrollItemRow> rows, Long payrollId, String name, String type, Object rawAmount) {
        if (rawAmount instanceof Number num && num.doubleValue() > 0.0) {
            BigDecimal bd = BigDecimal.valueOf(num.doubleValue()).setScale(2, RoundingMode.HALF_UP);
            rows.add(new PayrollItemRow(payrollId, name, type, bd));
        }
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}