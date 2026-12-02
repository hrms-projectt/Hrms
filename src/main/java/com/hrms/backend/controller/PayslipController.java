package com.hrms.backend.controller;

import com.hrms.backend.service.PayslipService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payslips")
@CrossOrigin(originPatterns = "*")
public class PayslipController {

    private final PayslipService payslipService;

    public PayslipController(PayslipService payslipService) {
        this.payslipService = payslipService;
    }

    @GetMapping
    public ResponseEntity<?> getPayslips(
            @RequestParam(required = false) Long employeeId,
            Authentication authentication) {
        return ResponseEntity.ok(payslipService.getPayslipList(employeeId, authentication));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getPayslipById(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(payslipService.getPayslipDetail(id, authentication));
    }

    @GetMapping("/ytd")
    public ResponseEntity<?> getYtdSummary(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) String financialYear,
            Authentication authentication) {
        return ResponseEntity.ok(payslipService.getYtdSummary(employeeId, financialYear, authentication));
    }
}