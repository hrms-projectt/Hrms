package com.hrms.backend.service;

import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrms.backend.entity.PayrollAuditLog;
import com.hrms.backend.repository.PayrollAuditLogRepository;

@Service
public class PayrollAuditService {

    private final PayrollAuditLogRepository auditLogRepository;

    public PayrollAuditService(PayrollAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void logChange(
            Long payrollId,
            Long payrollItemId,
            Long employeeId,
            String payrollMonth,
            String fieldName,
            Object previousValue,
            Object newValue,
            String changedBy,
            String reason
    ) {
        String prevStr = previousValue != null ? previousValue.toString() : null;
        String newStr = newValue != null ? newValue.toString() : null;

        if (Objects.equals(prevStr, newStr)) {
            return;
        }

        PayrollAuditLog log = new PayrollAuditLog();
        log.setPayrollId(payrollId);
        log.setPayrollItemId(payrollItemId);
        log.setEmployeeId(employeeId);
        log.setPayrollMonth(payrollMonth);
        log.setFieldName(fieldName);
        log.setPreviousValue(prevStr);
        log.setNewValue(newStr);
        log.setChangedBy(changedBy != null ? changedBy : "SYSTEM");
        log.setReason(reason);
        log.setChangedAt(LocalDateTime.now());

        auditLogRepository.save(log);
    }
}