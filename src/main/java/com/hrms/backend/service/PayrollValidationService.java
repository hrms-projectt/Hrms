package com.hrms.backend.service;

import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.hrms.backend.exception.PayrollValidationException;

@Service
public class PayrollValidationService {

    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");

    public void validateEmployeeForPayroll(Long employeeId, String bankAccount, String pan, int lopDays, int workingDays) {
        if (bankAccount == null || bankAccount.isBlank()) {
            throw new PayrollValidationException(employeeId, "MISSING_BANK_ACCOUNT",
                    "Bank account details are missing");
        }
        if (pan == null || !PAN_PATTERN.matcher(pan.trim().toUpperCase()).matches()) {
            throw new PayrollValidationException(employeeId, "INVALID_PAN_FORMAT",
                    "PAN is missing or invalid format (expected ABCDE1234F)");
        }
        if (workingDays <= 0 || lopDays < 0 || lopDays > workingDays) {
            throw new PayrollValidationException(employeeId, "INVALID_LOP_DAYS",
                    "LOP days (" + lopDays + ") cannot exceed working days (" + workingDays + ")");
        }
    }
}