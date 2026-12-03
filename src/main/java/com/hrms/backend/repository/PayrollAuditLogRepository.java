package com.hrms.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.entity.PayrollAuditLog;

public interface PayrollAuditLogRepository extends JpaRepository<PayrollAuditLog, Long> {
    List<PayrollAuditLog> findByPayrollMonthOrderByChangedAtDesc(String payrollMonth);
    List<PayrollAuditLog> findByPayrollIdOrderByChangedAtDesc(Long payrollId);
}