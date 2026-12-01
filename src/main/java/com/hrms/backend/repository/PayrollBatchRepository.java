package com.hrms.backend.repository;

import com.hrms.backend.entity.PayrollBatch;
import com.hrms.backend.entity.PayrollBatch.BatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PayrollBatchRepository extends JpaRepository<PayrollBatch, Long> {

    Optional<PayrollBatch> findByPayrollMonth(String payrollMonth);

    boolean existsByPayrollMonthAndStatus(String payrollMonth, BatchStatus status);

    Optional<PayrollBatch> findTopByPayrollMonthOrderByVersionDesc(String payrollMonth);

    List<PayrollBatch> findByPayrollMonthOrderByVersionDesc(String payrollMonth);
}