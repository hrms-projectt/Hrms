-- V-33 / V-41: Add indexes on payroll and payroll_items

CREATE INDEX IF NOT EXISTS idx_payroll_employee_id
    ON payroll (employee_id);

CREATE INDEX IF NOT EXISTS idx_payroll_payroll_month
    ON payroll (payroll_month);

CREATE INDEX IF NOT EXISTS idx_payroll_status
    ON payroll (status);

CREATE INDEX IF NOT EXISTS idx_payroll_employee_month_status
    ON payroll (employee_id, payroll_month, status);

CREATE INDEX IF NOT EXISTS idx_payroll_batch_id
    ON payroll (batch_id);

CREATE INDEX IF NOT EXISTS idx_payroll_items_payroll_id
    ON payroll_items (payroll_id);

CREATE INDEX IF NOT EXISTS idx_payroll_items_payroll_component_type
    ON payroll_items (payroll_id, component_type);