-- ============================================================
-- V4__init_fin_policy_schema.sql
-- BlueMoon Apartment Management System - FIN Module (Sprint 2)
-- UC-FIN-001 (FeeType) & UC-FIN-002 (FeePolicy), BR-FIN-001..009
-- MySQL 8.0 / Flyway Migration
-- ============================================================

CREATE TABLE IF NOT EXISTS fee_types (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    code        VARCHAR(30)     NOT NULL COMMENT 'Mã khoản thu duy nhất (ví dụ: MGMT, SVC)',
    name        VARCHAR(150)    NOT NULL COMMENT 'Tên khoản thu',
    category    VARCHAR(20)     NOT NULL COMMENT 'SERVICE | MANAGEMENT | PARKING | DONATION | OTHER',
    mandatory   BOOLEAN         NOT NULL DEFAULT TRUE COMMENT 'TRUE = bắt buộc, FALSE = tự nguyện (DONATION luôn FALSE)',
    active      BOOLEAN         NOT NULL DEFAULT TRUE,
    description VARCHAR(300)    NULL,
    created_at  DATETIME(6)     NOT NULL,
    updated_at  DATETIME(6)     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_fee_types_code (code),
    CONSTRAINT chk_fee_types_category CHECK (category IN ('SERVICE', 'MANAGEMENT', 'PARKING', 'DONATION', 'OTHER')),
    CONSTRAINT chk_fee_types_donation CHECK (category <> 'DONATION' OR mandatory = FALSE)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Danh mục loại khoản thu';

CREATE TABLE IF NOT EXISTS fee_policies (
    id                 BIGINT          NOT NULL AUTO_INCREMENT,
    fee_type_id        BIGINT          NOT NULL,
    calculation_method VARCHAR(30)     NOT NULL COMMENT 'PER_AREA | FIXED_PER_HOUSEHOLD | PER_VEHICLE | MANUAL_AMOUNT',
    unit_price         DECIMAL(15,2)   NOT NULL COMMENT 'Đơn giá >= 0, DECIMAL(15,2) (BR-FIN-001)',
    billing_cycle      VARCHAR(20)     NOT NULL COMMENT 'MONTHLY | ONE_TIME | PER_CAMPAIGN',
    unit_type          VARCHAR(20)     NULL COMMENT 'NULL = mọi loại Unit; APARTMENT | PENTHOUSE | KIOSK',
    effective_from     DATE            NOT NULL,
    effective_to       DATE            NULL,
    note               VARCHAR(300)    NULL,
    created_by         VARCHAR(50)     NOT NULL,
    created_at         DATETIME(6)     NOT NULL,
    updated_at         DATETIME(6)     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_fee_policies_fee_type
        FOREIGN KEY (fee_type_id) REFERENCES fee_types (id) ON DELETE RESTRICT,
    CONSTRAINT chk_fee_policies_method
        CHECK (calculation_method IN ('PER_AREA', 'FIXED_PER_HOUSEHOLD', 'PER_VEHICLE', 'MANUAL_AMOUNT')),
    CONSTRAINT chk_fee_policies_cycle
        CHECK (billing_cycle IN ('MONTHLY', 'ONE_TIME', 'PER_CAMPAIGN')),
    CONSTRAINT chk_fee_policies_unit_type
        CHECK (unit_type IS NULL OR unit_type IN ('APARTMENT', 'PENTHOUSE', 'KIOSK')),
    CONSTRAINT chk_fee_policies_price
        CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Chính sách tính phí có hiệu lực theo thời gian';

CREATE INDEX idx_fee_policies_lookup ON fee_policies (fee_type_id, unit_type, effective_from, effective_to);
