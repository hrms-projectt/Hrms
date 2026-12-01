package com.hrms.backend.exception;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PayrollExceptionHandler {

    @ExceptionHandler(PayrollValidationException.class)
    public ResponseEntity<?> handlePayrollValidation(PayrollValidationException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", ex.getEmployeeId());
        body.put("errorCode", ex.getErrorCode());
        body.put("message", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }
}