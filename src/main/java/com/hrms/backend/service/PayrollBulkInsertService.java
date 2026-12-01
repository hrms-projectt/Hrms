package com.hrms.backend.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PayrollBulkInsertService {

    private final JdbcTemplate jdbcTemplate;

    public PayrollBulkInsertService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record PayrollItemRow(Long payrollId, String componentName, String componentType, BigDecimal amount) {
    }

    @Transactional
    public void batchInsertPayrollItems(List<PayrollItemRow> items) {
        if (items == null || items.isEmpty()) {
            return;
        }

        String sql = """
            INSERT INTO payroll_items (payroll_id, component_name, component_type, amount)
            VALUES (?, ?, ?, ?)
        """;

        jdbcTemplate.batchUpdate(sql, items, 500, (ps, item) -> {
            ps.setLong(1, item.payrollId());
            ps.setString(2, item.componentName());
            ps.setString(3, item.componentType());
            ps.setBigDecimal(4, item.amount());
        });
    }
}