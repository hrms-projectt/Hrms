
-- V-26: Add formula and effective-date columns

ALTER TABLE salary_component
    ADD COLUMN IF NOT EXISTS formula_string VARCHAR(255),
    ADD COLUMN IF NOT EXISTS effective_from DATE,
    ADD COLUMN IF NOT EXISTS effective_to DATE;

ALTER TABLE payroll_batches
    ADD COLUMN IF NOT EXISTS formula_string VARCHAR(255),
    ADD COLUMN IF NOT EXISTS effective_from DATE,
    ADD COLUMN IF NOT EXISTS effective_to DATE;
