-- ============================================================
-- V5__init_fin_collection_schema.sql
-- BlueMoon Apartment Management System - FIN Module (Sprint 2)
-- UC-FIN-003 (CollectionPeriod - Kỳ thu / Đợt đóng góp)
-- BR-FIN-008, BR-FIN-009, BR-FIN-018
-- MySQL 8.0 / Flyway Migration
-- ============================================================

CREATE TABLE IF NOT EXISTS collection_periods (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    fee_type_id    BIGINT          NOT NULL,
    code           VARCHAR(50)     NOT NULL COMMENT 'Mã kỳ thu duy nhất (ví dụ: 2026-11, DON-2026-11)',
    name           VARCHAR(150)    NOT NULL COMMENT 'Tên kỳ thu / đợt vận động đóng góp',
    start_date     DATE            NOT NULL,
    end_date       DATE            NOT NULL,
    due_date       DATE            NOT NULL,
    status         VARCHAR(20)     NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT | OPEN | CLOSED',
    default_amount DECIMAL(15,2)   NULL COMMENT 'Mức đóng mặc định (0 cho đợt đóng góp tự nguyện, BR-FIN-008)',
    description    VARCHAR(300)    NULL,
    created_by     VARCHAR(50)     NOT NULL,
    created_at     DATETIME(6)     NOT NULL,
    updated_at     DATETIME(6)     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_collection_periods_code (code),
    CONSTRAINT fk_collection_periods_fee_type
        FOREIGN KEY (fee_type_id) REFERENCES fee_types (id) ON DELETE RESTRICT,
    CONSTRAINT chk_collection_periods_status
        CHECK (status IN ('DRAFT', 'OPEN', 'CLOSED')),
    CONSTRAINT chk_collection_periods_dates
        CHECK (end_date >= start_date AND due_date >= start_date),
    CONSTRAINT chk_collection_periods_default_amount
        CHECK (default_amount IS NULL OR default_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Kỳ thu định kỳ và đợt vận động đóng góp tự nguyện';

CREATE INDEX idx_collection_periods_lookup ON collection_periods (fee_type_id, status, start_date, end_date);
