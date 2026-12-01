package com.hrms.backend.service;

import com.hrms.backend.entity.Payroll;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PayrollProcessingService {

    private final BulkPayrollProcessor bulkPayrollProcessor;

    public PayrollProcessingService(BulkPayrollProcessor bulkPayrollProcessor) {
        this.bulkPayrollProcessor = bulkPayrollProcessor;
    }

    public List<Payroll> processMonthlyPayroll(String monthStr) {
        return bulkPayrollProcessor.processMonthlyPayroll(monthStr);
    }
}