
package com.hrms.backend.service;

import com.hrms.backend.entity.*;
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

    private final EmployeeRepository employeeRepository;
    private final SalaryStructureRepository structureRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PayrollRepository payrollRepository;
    private final PayrollBatchRepository payrollBatchRepository;
    private final PayrollBatchService payrollBatchService;
    private final SalaryCalculationService salaryCalculationService;
    private final PayrollValidationService payrollValidationService;
    private final PayrollBulkInsertService payrollBulkInsertService;

    public PayrollProcessingService(
            EmployeeRepository employeeRepository,
            SalaryStructureRepository structureRepository,
            LeaveRequestRepository leaveRequestRepository,
            PayrollRepository payrollRepository,
            PayrollBatchRepository payrollBatchRepository,
            PayrollBatchService payrollBatchService,
            SalaryCalculationService salaryCalculationService,
            PayrollValidationService payrollValidationService,
            PayrollBulkInsertService payrollBulkInsertService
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
    }

    @Transactional
    public List<Payroll> processMonthlyPayroll(String monthStr) {

        YearMonth ym;

        try {
            ym = YearMonth.parse(monthStr);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Invalid payroll month. Expected YYYY-MM."
            );
        }

        // Task N-23: Create a new immutable batch version
        PayrollBatch batch =
                payrollBatchService.createNextVersionBatch(monthStr, "SYSTEM");

        LocalDate startOfMonth = ym.atDay(1);
        LocalDate endOfMonth = ym.atEndOfMonth();

        int workingDaysInMonth = 26;

        List<Employee> employees = employeeRepository.findAll();
        List<SalaryStructure> allStructures = structureRepository.findAll();

        SalaryStructure fallbackStructure =
                allStructures.isEmpty() ? null : allStructures.get(0);

        List<Payroll> payrollHeaders = new ArrayList<>();
        List<BreakdownEntry> breakdowns = new ArrayList<>();

        double batchTotalGross = 0.0;
        double batchTotalDeductions = 0.0;
        double batchTotalNet = 0.0;

        for (Employee emp : employees) {

            if (emp.getStatus() != null
                    && !"ACTIVE".equalsIgnoreCase(emp.getStatus())) {
                continue;
            }

            // 1. Fetch approved unpaid leave days (LOP)
            List<LeaveRequest> approvedLeaves =
                    leaveRequestRepository
                            .findByEmployeeIdAndStatusAndStartDateGreaterThanEqualAndEndDateLessThanEqual(
                                    emp.getId(),
                                    "APPROVED",
                                    startOfMonth,
                                    endOfMonth
                            );

            int lopDays = (int) Math.round(
                    approvedLeaves.stream()
                            .filter(l -> "UNPAID".equalsIgnoreCase(l.getLeaveType()))
                            .mapToDouble(LeaveRequest::getTotalDays)
                            .sum()
            );

            // 2. Task N-24: Validate employee payroll details
            payrollValidationService.validateEmployeeForPayroll(
                    emp.getId(),
                    emp.getBankAccountNumber(),
                    emp.getPanNumber(),
                    lopDays,
                    workingDaysInMonth
            );

            // 3. Match employee designation to SalaryStructure
            SalaryStructure matchedStructure =
                    allStructures.stream()
                            .filter(s -> s.getDesignation() != null
                                    && emp.getDesignation() != null
                                    && s.getDesignation().equalsIgnoreCase(
                                            emp.getDesignation()
                                    ))
                            .findFirst()
                            .orElse(fallbackStructure);

            // 4. Calculate salary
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

            double gross =
                    ((Number) calc.get("grossSalary")).doubleValue();

            double totalDeductions =
                    ((Number) calc.get("totalDeductions")).doubleValue();

            double lopDeduction =
                    ((Number) calc.get("lopDeduction")).doubleValue();

            double net =
                    ((Number) calc.get("netSalary")).doubleValue();

            Payroll payroll = new Payroll();

            payroll.setBatchId(batch.getId());
            payroll.setEmployeeId(emp.getId());
            payroll.setEmployeeName(
                    emp.getFirstName() + " " + emp.getLastName()
            );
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

        // Save payroll headers first to generate payroll IDs
        List<Payroll> savedPayrolls =
                payrollRepository.saveAllAndFlush(payrollHeaders);

        // Task N-25: Collect payroll items for JDBC batch insertion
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

        // Update payroll batch summary totals
        batch.setTotalEmployees(savedPayrolls.size());
        batch.setTotalGross(round2(batchTotalGross));
        batch.setTotalDeductions(round2(batchTotalDeductions));
        batch.setTotalNet(round2(batchTotalNet));

        payrollBatchRepository.save(batch);

        return savedPayrolls;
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
