package com.hrms.backend.exception;

public class PayrollValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Long employeeId;
    private final String errorCode;

    public PayrollValidationException(Long employeeId, String errorCode, String message) {
        super(message);
        this.employeeId = employeeId;
        this.errorCode = errorCode;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getErrorCode() {
        return errorCode;
    }
}