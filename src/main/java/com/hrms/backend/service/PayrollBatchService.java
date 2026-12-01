package com.hrms.backend.service;

import com.hrms.backend.entity.PayrollBatch;
import com.hrms.backend.entity.PayrollBatch.BatchStatus;
import com.hrms.backend.repository.PayrollBatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Service
public class PayrollBatchService {

    private final PayrollBatchRepository payrollBatchRepository;

    public PayrollBatchService(PayrollBatchRepository payrollBatchRepository) {
        this.payrollBatchRepository = payrollBatchRepository;
    }

    public List<PayrollBatch> getAllBatches() {
        return payrollBatchRepository.findAll();
    }

    public PayrollBatch getBatchByMonth(String payrollMonth) {
        return payrollBatchRepository.findTopByPayrollMonthOrderByVersionDesc(payrollMonth)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No payroll batch found for month: " + payrollMonth));
    }

    // Task N-23: Fetch full version history for a month
    public List<PayrollBatch> getBatchVersions(String payrollMonth) {
        return payrollBatchRepository.findByPayrollMonthOrderByVersionDesc(payrollMonth);
    }

    public boolean isMonthLocked(String payrollMonth) {
        return payrollMonth != null
                && payrollBatchRepository.existsByPayrollMonthAndStatus(payrollMonth, BatchStatus.LOCKED);
    }

    // Reusable N-19 guard
    public void assertMonthNotLocked(String payrollMonth) {
        if (isMonthLocked(payrollMonth)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Payroll batch for " + payrollMonth + " is LOCKED. Salary and attendance cannot be modified.");
        }
    }

    @Transactional
    public PayrollBatch createBatch(String payrollMonth, String createdBy) {
        validateMonthFormat(payrollMonth);
        if (payrollBatchRepository.findTopByPayrollMonthOrderByVersionDesc(payrollMonth).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Payroll batch already exists for month: " + payrollMonth);
        }

        return saveVersionedBatch(payrollMonth, 1, createdBy);
    }

    // Task N-23: Creates an immutable new version (v1 -> v2 -> v3) whenever payroll is re-processed
    @Transactional
    public PayrollBatch createNextVersionBatch(String payrollMonth, String createdBy) {
        validateMonthFormat(payrollMonth);
        assertMonthNotLocked(payrollMonth);

        Optional<PayrollBatch> latest = payrollBatchRepository.findTopByPayrollMonthOrderByVersionDesc(payrollMonth);
        int nextVersion = latest.map(b -> (b.getVersion() != null ? b.getVersion() : 1) + 1).orElse(1);

        return saveVersionedBatch(payrollMonth, nextVersion, createdBy);
    }

    private PayrollBatch saveVersionedBatch(String payrollMonth, int version, String createdBy) {
        YearMonth ym = YearMonth.parse(payrollMonth);
        PayrollBatch batch = new PayrollBatch(payrollMonth, createdBy);
        batch.setVersion(version);
        batch.setEffectiveFrom(ym.atDay(1));
        batch.setEffectiveTo(ym.atEndOfMonth());
        return payrollBatchRepository.save(batch);
    }

    private void validateMonthFormat(String payrollMonth) {
        if (payrollMonth == null || !payrollMonth.matches("\\d{4}-(0[1-9]|1[0-2])")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "payrollMonth must be in YYYY-MM format (e.g., 2026-11)");
        }
    }

    @Transactional
    public PayrollBatch transitionStatus(Long batchId, BatchStatus targetStatus, String actor) {
        PayrollBatch batch = payrollBatchRepository.findById(batchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Payroll batch not found with id: " + batchId));

        BatchStatus current = batch.getStatus();

        if (current == BatchStatus.LOCKED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Payroll batch for " + batch.getPayrollMonth() + " is already LOCKED and cannot be modified.");
        }

        boolean validTransition = switch (current) {
            case DRAFT -> targetStatus == BatchStatus.PROCESSING;
            case PROCESSING -> targetStatus == BatchStatus.APPROVED || targetStatus == BatchStatus.DRAFT;
            case APPROVED -> targetStatus == BatchStatus.LOCKED || targetStatus == BatchStatus.PROCESSING;
            case LOCKED -> false;
        };

        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition from " + current + " to " + targetStatus);
        }

        batch.setStatus(targetStatus);
        String performedBy = (actor == null || actor.isBlank()) ? "SYSTEM_ADMIN" : actor;

        if (targetStatus == BatchStatus.APPROVED) {
            batch.setApprovedBy(performedBy);
            batch.setApprovedAt(LocalDateTime.now());
        } else if (targetStatus == BatchStatus.LOCKED) {
            batch.setLockedBy(performedBy);
            batch.setLockedAt(LocalDateTime.now());
        }

        return payrollBatchRepository.save(batch);
    }
}