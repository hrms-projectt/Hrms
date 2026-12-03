
package com.hrms.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrms.backend.entity.Employee;
import com.hrms.backend.entity.Payroll;
import com.hrms.backend.entity.PayrollBatch;
import com.hrms.backend.entity.SalaryStructure;
import com.hrms.backend.exception.PayrollValidationException;
import com.hrms.backend.repository.EmployeeRepository;
import com.hrms.backend.repository.PayrollBatchRepository;
import com.hrms.backend.repository.PayrollRepository;
import com.hrms.backend.repository.SalaryStructureRepository;
import com.hrms.backend.service.PayrollBulkInsertService.PayrollItemRow;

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
    private final LeaveDataService leaveDataService;
    private final SalaryStructureRepository structureRepository;
    private final PayrollRepository payrollRepository;
    private final PayrollBatchRepository payrollBatchRepository;
    private final PayrollBatchService payrollBatchService;
    private final SalaryCalculationService salaryCalculationService;
    private final PayrollValidationService payrollValidationService;
    private final PayrollBulkInsertService payrollBulkInsertService;

    public PayrollProcessingService(
            EmployeeRepository employeeRepository,
            LeaveDataService leaveDataService,
            SalaryStructureRepository structureRepository,
            PayrollRepository payrollRepository,
            PayrollBatchRepository payrollBatchRepository,
            PayrollBatchService payrollBatchService,
            SalaryCalculationService salaryCalculationService,
            PayrollValidationService payrollValidationService,
            PayrollBulkInsertService payrollBulkInsertService
    ) {
        this.employeeRepository = employeeRepository;
        this.leaveDataService = leaveDataService;
        this.structureRepository = structureRepository;
        this.payrollRepository = payrollRepository;
        this.payrollBatchRepository = payrollBatchRepository;
        this.payrollBatchService = payrollBatchService;
        this.salaryCalculationService = salaryCalculationService;
        this.payrollValidationService = payrollValidationService;
        this.payrollBulkInsertService = payrollBulkInsertService;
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
            throw new IllegalArgumentException(
                    "Invalid payroll month. Expected YYYY-MM."
            );
        }

        // Create the next immutable payroll batch version.
        PayrollBatch batch =
                payrollBatchService.createNextVersionBatch(monthStr, "SYSTEM");

        // Prevent duplicate payroll rows when rerunning the same unlocked month.
        List<Payroll> existingForMonth =
                payrollRepository.findByPayrollMonth(monthStr);

        if (!existingForMonth.isEmpty()) {
            payrollRepository.deleteAll(existingForMonth);
            payrollRepository.flush();
        }

        int workingDaysInMonth = 26;

        // Fetch LOP days after excluding organization holidays and weekly offs.
        Map<Long, Double> lopDaysByEmployee =
                leaveDataService.getLopDaysForAllEmployees(ym);

        List<Employee> employees = employeeRepository.findAll();

        List<SalaryStructure> allStructures = structureRepository.findAll();

        SalaryStructure fallbackStructure =
                allStructures.isEmpty() ? null : allStructures.get(0);

        List<Payroll> payrollHeaders = new ArrayList<>();

        List<BreakdownEntry> breakdowns = new ArrayList<>();

        List<PayrollErrorItem> errors = new ArrayList<>();

        // V-36: Accumulate batch totals using BigDecimal.
        BigDecimal batchTotalGross = BigDecimal.ZERO;
        BigDecimal batchTotalDeductions = BigDecimal.ZERO;
        BigDecimal batchTotalNet = BigDecimal.ZERO;

        for (Employee emp : employees) {

            if (emp.getStatus() != null
                    && !"ACTIVE".equalsIgnoreCase(emp.getStatus())) {
                continue;
            }

            // 1. Fetch LOP days after excluding organization holidays and weekly offs.
            int lopDays = (int) Math.round(
                    lopDaysByEmployee.getOrDefault(emp.getId(), 0.0)
            );

            // 2. Validate employee payroll details.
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

            // 3. Match employee designation to SalaryStructure.
            SalaryStructure matchedStructure =
                    allStructures.stream()
                            .filter(s -> s.getDesignation() != null
                                    && emp.getDesignation() != null
                                    && s.getDesignation().equalsIgnoreCase(
                                            emp.getDesignation()
                                    ))
                            .findFirst()
                            .orElse(fallbackStructure);

            // 4. Calculate salary.
            Map<String, Object> calc;

            if (matchedStructure != null
                    && matchedStructure.getComponents() != null
                    && !matchedStructure.getComponents().isEmpty()) {

                calc = salaryCalculationService.calculateFromStructure(
                        matchedStructure,
                        lopDays,
                        workingDaysInMonth,
                        0.0,
                        emp.getState()
                );

            } else {

                calc = salaryCalculationService.calculateSalaryBreakdown(
                        15000.0,
                        6000.0,
                        4000.0,
                        0.0,
                        lopDays,
                        workingDaysInMonth,
                        emp.getState()
                );
            }

            // 5. Read and round calculated amounts.
            double gross =
                    round2(((Number) calc.get("grossSalary")).doubleValue());

            double totalDeductions =
                    round2(((Number) calc.get("totalDeductions")).doubleValue());

            double lopDeduction =
                    round2(((Number) calc.get("lopDeduction")).doubleValue());

            double net =
                    round2(((Number) calc.get("netSalary")).doubleValue());

            // 6. Create payroll header.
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

            // V-36: Add batch amounts using BigDecimal.
            batchTotalGross = batchTotalGross.add(BigDecimal.valueOf(gross));
            batchTotalDeductions =
                    batchTotalDeductions.add(BigDecimal.valueOf(totalDeductions));
            batchTotalNet = batchTotalNet.add(BigDecimal.valueOf(net));
        }

        // 7. Save payroll headers first to generate payroll IDs.
        List<Payroll> savedPayrolls =
                payrollRepository.saveAllAndFlush(payrollHeaders);

        // 8. Collect payroll items for JDBC batch insertion.
        List<PayrollItemRow> itemRows = new ArrayList<>();

        for (int i = 0; i < savedPayrolls.size(); i++) {

            Long payrollId = savedPayrolls.get(i).getId();

            Map<String, Object> calc =
                    breakdowns.get(i).values();

            addRowIfPositive(
                    itemRows, payrollId,
                    "Basic Salary", "EARNING", calc.get("basic")
            );

            addRowIfPositive(
                    itemRows, payrollId,
                    "HRA", "EARNING", calc.get("hra")
            );

            addRowIfPositive(
                    itemRows, payrollId,
                    "Allowances", "EARNING", calc.get("allowances")
            );

            addRowIfPositive(
                    itemRows, payrollId,
                    "Employee PF", "DEDUCTION", calc.get("pf")
            );

            addRowIfPositive(
                    itemRows, payrollId,
                    "Employee ESI", "DEDUCTION", calc.get("esi")
            );

            addRowIfPositive(
                    itemRows, payrollId,
                    "Professional Tax", "DEDUCTION",
                    calc.get("professionalTax")
            );

            addRowIfPositive(
                    itemRows, payrollId,
                    "Loss of Pay (LOP)", "DEDUCTION",
                    calc.get("lopDeduction")
            );
        }

        payrollBulkInsertService.batchInsertPayrollItems(itemRows);

        // 9. Update payroll batch summary totals.
        // V-36: Round batch totals using HALF_UP.
        double finalGross =
                batchTotalGross.setScale(2, RoundingMode.HALF_UP).doubleValue();

        double finalDeductions =
                batchTotalDeductions.setScale(2, RoundingMode.HALF_UP).doubleValue();

        double finalNet =
                batchTotalNet.setScale(2, RoundingMode.HALF_UP).doubleValue();

        batch.setTotalEmployees(savedPayrolls.size());
        batch.setTotalGross(finalGross);
        batch.setTotalDeductions(finalDeductions);
        batch.setTotalNet(finalNet);

        payrollBatchRepository.save(batch);

        // 10. Prepare payroll record summaries.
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

        // 11. Prepare response.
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

    private void addRowIfPositive(
            List<PayrollItemRow> rows,
            Long payrollId,
            String name,
            String type,
            Object rawAmount
    ) {

        if (rawAmount instanceof Number num
                && num.doubleValue() > 0.0) {

            BigDecimal bd = BigDecimal.valueOf(num.doubleValue())
                    .setScale(2, RoundingMode.HALF_UP);

            rows.add(
                    new PayrollItemRow(payrollId, name, type, bd)
            );
        }
    }

    private double round2(double value) {

        return BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
