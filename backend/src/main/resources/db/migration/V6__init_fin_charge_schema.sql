-- ============================================================
-- V6__init_fin_charge_schema.sql
-- BlueMoon Apartment Management System - FIN Module (Sprint 2)
-- UC-FIN-004 (HouseholdCharge kèm Snapshot & Khóa lạc quan)
-- BR-FIN-001, 002, 005, 006, 007, 011, 013, 017
-- MySQL 8.0 / Flyway Migration
-- ============================================================

CREATE TABLE IF NOT EXISTS household_charges (
    id                    BIGINT          NOT NULL AUTO_INCREMENT,
    collection_period_id  BIGINT          NOT NULL,
    fee_type_id           BIGINT          NOT NULL,
    household_id          BIGINT          NOT NULL,
    household_code        VARCHAR(50)     NOT NULL,
    unit_id               BIGINT          NOT NULL,
    unit_code             VARCHAR(30)     NOT NULL,
    unit_type             VARCHAR(20)     NULL,
    fee_policy_id         BIGINT          NULL,
    calculation_method    VARCHAR(30)     NOT NULL,
    unit_price_snapshot   DECIMAL(15,2)   NOT NULL,
    area_m2_snapshot      DECIMAL(10,2)   NULL,
    quantity_snapshot     DECIMAL(10,2)   NULL,
    amount_due            DECIMAL(15,2)   NOT NULL,
    amount_paid           DECIMAL(15,2)   NOT NULL DEFAULT 0.00,
    overpaid_amount       DECIMAL(15,2)   NOT NULL DEFAULT 0.00 COMMENT 'Tổng phần thanh toán vượt (BR-FIN-012)',
    status                VARCHAR(20)     NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID | PARTIAL | PAID | CANCELLED',
    note                  VARCHAR(300)    NULL,
    version               BIGINT          NOT NULL DEFAULT 0 COMMENT 'Khóa lạc quan (BR-FIN-013)',
    created_by            VARCHAR(50)     NOT NULL,
    created_at            DATETIME(6)     NOT NULL,
    updated_at            DATETIME(6)     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_household_charges_period
        FOREIGN KEY (collection_period_id) REFERENCES collection_periods (id) ON DELETE RESTRICT,
    CONSTRAINT fk_household_charges_fee_type
        FOREIGN KEY (fee_type_id) REFERENCES fee_types (id) ON DELETE RESTRICT,
    CONSTRAINT fk_household_charges_policy
        FOREIGN KEY (fee_policy_id) REFERENCES fee_policies (id) ON DELETE RESTRICT,
    CONSTRAINT chk_household_charges_status
        CHECK (status IN ('UNPAID', 'PARTIAL', 'PAID', 'CANCELLED')),
    CONSTRAINT chk_household_charges_amounts
        CHECK (amount_due >= 0 AND amount_paid >= 0 AND overpaid_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Nghĩa vụ thu của hộ kèm snapshot chính sách';

CREATE INDEX idx_household_charges_period ON household_charges (collection_period_id, status);
CREATE INDEX idx_household_charges_household ON household_charges (household_id, status);
CREATE INDEX idx_household_charges_unit ON household_charges (unit_id, status);
CREATE INDEX idx_household_charges_fee_type ON household_charges (fee_type_id, status);
