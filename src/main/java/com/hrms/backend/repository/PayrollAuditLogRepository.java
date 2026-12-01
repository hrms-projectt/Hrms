package com.hrms.backend.repository;

import com.hrms.backend.entity.PayrollAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PayrollAuditLogRepository extends JpaRepository<PayrollAuditLog, Long> {
    List<PayrollAuditLog> findByPayrollMonthOrderByChangedAtDesc(String payrollMonth);
    List<PayrollAuditLog> findByPayrollIdOrderByChangedAtDesc(Long payrollId);
}