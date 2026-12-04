package com.hrms.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import org.apache.commons.jexl3.JexlBuilder;
import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.MapContext;
import org.apache.commons.jexl3.introspection.JexlSandbox;
import org.springframework.stereotype.Service;

@Service
public class DynamicFormulaEngine {

    private final JexlEngine jexl;

    public DynamicFormulaEngine() {
        JexlSandbox sandbox = new JexlSandbox(false); // blocks arbitrary Java class access
        this.jexl = new JexlBuilder()
                .sandbox(sandbox)
                .cache(256)
                .strict(true)
                .silent(false)
                .create();
    }

    public BigDecimal evaluate(String formulaString, BigDecimal fixedAmount, Map<String, BigDecimal> variables) {
        if (formulaString == null || formulaString.isBlank()) {
            return (fixedAmount != null ? fixedAmount : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }
        try {
            JexlExpression expression = jexl.createExpression(formulaString.trim());
            JexlContext context = new MapContext();
            if (variables != null) {
                variables.forEach((k, v) -> context.set(k, v != null ? v.doubleValue() : 0.0));
            }
            Object result = expression.evaluate(context);
            if (result instanceof Number num) {
                return BigDecimal.valueOf(num.doubleValue()).setScale(2, RoundingMode.HALF_UP);
            }
            throw new IllegalArgumentException("Formula did not return a number: " + formulaString);
        } catch (JexlException ex) {
            throw new IllegalArgumentException("Invalid formula '" + formulaString + "': " + ex.getMessage(), ex);
        }
    }
}