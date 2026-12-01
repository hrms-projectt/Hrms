package com.hrms.backend.controller;

import com.hrms.backend.dto.ReconciliationReportDto;
import com.hrms.backend.entity.*;
import com.hrms.backend.repository.*;
import com.hrms.backend.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payroll")
@CrossOrigin(originPatterns = "*")
public class PayrollController {

    private final SalaryComponentRepository componentRepository;
    private final SalaryStructureRepository structureRepository;
    private final PayrollRepository payrollRepository;
    private final AuditLogRepository auditLogRepository;
    private final PayrollProcessingService payrollService;
    private final PayrollAuditService payrollAuditService;
    private final PayrollAuditLogRepository payrollAuditLogRepository;
    private final PayrollReconciliationService payrollReconciliationService;
    private final DynamicFormulaEngine dynamicFormulaEngine;
    private final ArrearsCalculationService arrearsCalculationService;

    public PayrollController(SalaryComponentRepository componentRepository,
                             SalaryStructureRepository structureRepository,
                             PayrollRepository payrollRepository,
                             AuditLogRepository auditLogRepository,
                             PayrollProcessingService payrollService,
                             PayrollAuditService payrollAuditService,
                             PayrollAuditLogRepository payrollAuditLogRepository,
                             PayrollReconciliationService payrollReconciliationService,
                             DynamicFormulaEngine dynamicFormulaEngine,
                             ArrearsCalculationService arrearsCalculationService) {
        this.componentRepository = componentRepository;
        this.structureRepository = structureRepository;
        this.payrollRepository = payrollRepository;
        this.auditLogRepository = auditLogRepository;
        this.payrollService = payrollService;
        this.payrollAuditService = payrollAuditService;
        this.payrollAuditLogRepository = payrollAuditLogRepository;
        this.payrollReconciliationService = payrollReconciliationService;
        this.dynamicFormulaEngine = dynamicFormulaEngine;
        this.arrearsCalculationService = arrearsCalculationService;
    }

    @PostMapping("/components")
    public ResponseEntity<?> createComponent(@RequestBody SalaryComponent component) {
        if (component.getName() == null || component.getName().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Component name is required"));
        }
        if (componentRepository.existsByNameIgnoreCase(component.getName().trim())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Salary component already exists"));
        }
        component.setName(component.getName().trim());
        return ResponseEntity.status(HttpStatus.CREATED).body(componentRepository.save(component));
    }

    @GetMapping("/components")
    public ResponseEntity<List<SalaryComponent>> getAllComponents() {
        return ResponseEntity.ok(componentRepository.findAll());
    }

    @PostMapping("/structure")
    public ResponseEntity<?> saveSalaryStructure(@RequestBody SalaryStructure structure) {
        if (structure.getDesignation() == null || structure.getDesignation().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Designation is required"));
        }
        if (structure.getComponents() == null || structure.getComponents().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "At least one salary component is required"));
        }

        double calculatedSum = structure.getComponents().values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();

        if (structure.getTotalEarnings() != null && Math.abs(structure.getTotalEarnings() - calculatedSum) > 0.01) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation failed: totalEarnings (" + structure.getTotalEarnings() +
                            ") does not equal sum of components (" + calculatedSum + ")"
            ));
        }

        structure.setTotalEarnings(calculatedSum);
        return ResponseEntity.status(HttpStatus.CREATED).body(structureRepository.save(structure));
    }

    @GetMapping("/structure")
    public ResponseEntity<List<SalaryStructure>> getAllStructures() {
        return ResponseEntity.ok(structureRepository.findAll());
    }

    @PostMapping("/process/{month}")
    public ResponseEntity<?> processPayroll(@PathVariable String month) {
        List<Payroll> results = payrollService.processMonthlyPayroll(month);
        return ResponseEntity.ok(Map.of(
                "message", "Payroll processed in Draft status for " + month,
                "totalEmployeesProcessed", results.size(),
                "records", results
        ));
    }

    @GetMapping("/draft/{month}")
    public ResponseEntity<List<Payroll>> getDraftPayrolls(@PathVariable String month) {
        return ResponseEntity.ok(payrollRepository.findByPayrollMonth(month));
    }

    // Tasks T-15 & N-26: Manual Override with Field-Level Audit Logging (previous_value -> new_value)
    @PutMapping("/{id}/adjust")
    public ResponseEntity<?> manualAdjustment(@PathVariable Long id,
                                              @RequestBody Map<String, Double> adjustments,
                                              Authentication auth) {
        Payroll payroll = payrollRepository.findById(id).orElse(null);
        if (payroll == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Payroll record not found"));
        }

        Double oldGross = payroll.getGrossSalary();
        Double oldDeductions = payroll.getTotalDeductions();
        Double oldNet = payroll.getNetSalary();

        Double newGross = adjustments.getOrDefault("grossSalary", oldGross);
        Double newDeductions = adjustments.getOrDefault("totalDeductions", oldDeductions);
        double newNet = Math.max(0.0, newGross - newDeductions);

        payroll.setGrossSalary(newGross);
        payroll.setTotalDeductions(newDeductions);
        payroll.setNetSalary(newNet);
        Payroll updated = payrollRepository.save(payroll);

        String actor = (auth != null) ? auth.getName() : "FINANCE_ADMIN";
        auditLogRepository.save(new AuditLog(
                "PAYROLL_MANUAL_ADJUSTMENT", "Payroll", payroll.getId(), actor,
                "Adjusted Gross=" + newGross + ", Deductions=" + newDeductions + ", Net=" + newNet
        ));

        // Task N-26: Granular previous_value -> new_value audit trail
        payrollAuditService.logChange(payroll.getId(), null, payroll.getEmployeeId(),
                payroll.getPayrollMonth(), "grossSalary", oldGross, newGross, actor, "Manual payroll adjustment");
        payrollAuditService.logChange(payroll.getId(), null, payroll.getEmployeeId(),
                payroll.getPayrollMonth(), "totalDeductions", oldDeductions, newDeductions, actor, "Manual payroll adjustment");
        payrollAuditService.logChange(payroll.getId(), null, payroll.getEmployeeId(),
                payroll.getPayrollMonth(), "netSalary", oldNet, newNet, actor, "Manual payroll adjustment");

        return ResponseEntity.ok(updated);
    }

    // Task N-26: View field-level audit logs for a month
    @GetMapping("/audit-logs/{month}")
    public ResponseEntity<List<PayrollAuditLog>> getPayrollAuditLogs(@PathVariable String month) {
        return ResponseEntity.ok(payrollAuditLogRepository.findByPayrollMonthOrderByChangedAtDesc(month));
    }

    // Task N-28: Pre-lock reconciliation report (Payroll Gross vs Structure/Attendance Gross)
    @GetMapping("/reconcile/{month}")
    public ResponseEntity<ReconciliationReportDto> reconcilePayroll(@PathVariable String month) {
        return ResponseEntity.ok(payrollReconciliationService.reconcileMonth(month));
    }

    // Task N-21: Evaluate dynamic salary formula (e.g., "Basic * 0.40")
    @PostMapping("/evaluate-formula")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> evaluateFormula(@RequestBody Map<String, Object> body) {
        String formula = body.get("formula") != null ? body.get("formula").toString() : null;
        BigDecimal fixedAmount = body.get("fixedAmount") != null
                ? new BigDecimal(body.get("fixedAmount").toString())
                : BigDecimal.ZERO;

        Map<String, BigDecimal> vars = new LinkedHashMap<>();
        if (body.get("variables") instanceof Map<?, ?> rawVars) {
            rawVars.forEach((k, v) -> {
                if (k != null && v != null) {
                    vars.put(k.toString(), new BigDecimal(v.toString()));
                }
            });
        }

        BigDecimal result = dynamicFormulaEngine.evaluate(formula, fixedAmount, vars);
        return ResponseEntity.ok(Map.of("formula", formula != null ? formula : "", "result", result));
    }

    // Task N-22: Calculate mid-month salary revision arrears
    @PostMapping("/calculate-arrears")
    public ResponseEntity<?> calculateArrears(@RequestBody Map<String, Object> body) {
        YearMonth month = YearMonth.parse(body.get("payrollMonth").toString());
        LocalDate effectiveDate = LocalDate.parse(body.get("revisionEffectiveDate").toString());
        BigDecimal oldGross = new BigDecimal(body.get("oldMonthlyGross").toString());
        BigDecimal newGross = new BigDecimal(body.get("newMonthlyGross").toString());

        BigDecimal arrears = arrearsCalculationService.calculateMidMonthArrears(month, effectiveDate, oldGross, newGross);
        return ResponseEntity.ok(Map.of(
                "payrollMonth", month.toString(),
                "revisionEffectiveDate", effectiveDate.toString(),
                "arrearsAmount", arrears
        ));
    }
}