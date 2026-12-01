
-- V-27: Add organization holidays and weekly-off configuration

-- 1. Add weekly-off configuration to organizations
ALTER TABLE organizations
ADD COLUMN IF NOT EXISTS weekly_off_days
VARCHAR(100) DEFAULT 'SATURDAY,SUNDAY';

-- 2. Create organization holidays table
CREATE TABLE IF NOT EXISTS organization_holidays (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    holiday_date DATE NOT NULL,
    name VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT fk_organization_holidays_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations(id)
);
