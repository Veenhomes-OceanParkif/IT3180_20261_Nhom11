-- ============================================================
-- V7__init_fin_payment_schema.sql
-- BlueMoon Apartment Management System - FIN Module (Sprint 2)
-- UC-FIN-005 (Ghi nhận thanh toán) & UC-FIN-006 (Hủy giao dịch VOIDED)
-- BR-FIN-001, 010, 011, 012, 013, 014; FR-FIN-006, 007, 009, 013
-- MySQL 8.0 / Flyway Migration
-- ============================================================

CREATE TABLE IF NOT EXISTS payment_transactions (
    id                   BIGINT          NOT NULL AUTO_INCREMENT,
    household_charge_id  BIGINT          NOT NULL,
    receipt_code         VARCHAR(50)     NOT NULL COMMENT 'Số phiếu thu duy nhất (ví dụ: PT-2026-000123)',
    amount_received      DECIMAL(15,2)   NOT NULL COMMENT 'Số tiền thực nhận > 0 (BR-FIN-001)',
    amount_applied       DECIMAL(15,2)   NOT NULL COMMENT 'Số tiền áp dụng vào công nợ = min(nhận, còn nợ)',
    overpaid_amount      DECIMAL(15,2)   NOT NULL DEFAULT 0.00 COMMENT 'Phần thanh toán vượt ghi nhận riêng (BR-FIN-012)',
    payment_method       VARCHAR(20)     NOT NULL COMMENT 'CASH | BANK_TRANSFER',
    paid_at              DATETIME(6)     NOT NULL COMMENT 'Thời điểm thu (không ở tương lai)',
    payer_name           VARCHAR(120)    NULL,
    reference_no         VARCHAR(80)     NULL COMMENT 'Số tham chiếu ngân hàng (bắt buộc & duy nhất với BANK_TRANSFER)',
    note                 VARCHAR(300)    NULL,
    status               VARCHAR(20)     NOT NULL DEFAULT 'POSTED' COMMENT 'POSTED | VOIDED (BR-FIN-014)',
    void_reason          VARCHAR(300)    NULL,
    voided_by            VARCHAR(50)     NULL,
    voided_at            DATETIME(6)     NULL,
    created_by           VARCHAR(50)     NOT NULL,
    created_at           DATETIME(6)     NOT NULL,
    updated_at           DATETIME(6)     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_payment_receipt_code (receipt_code),
    CONSTRAINT fk_payment_household_charge
        FOREIGN KEY (household_charge_id) REFERENCES household_charges (id) ON DELETE RESTRICT,
    CONSTRAINT chk_payment_amounts
        CHECK (amount_received > 0 AND amount_applied >= 0 AND overpaid_amount >= 0),
    CONSTRAINT chk_payment_method
        CHECK (payment_method IN ('CASH', 'BANK_TRANSFER')),
    CONSTRAINT chk_payment_status
        CHECK (status IN ('POSTED', 'VOIDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Giao dịch thanh toán (không xóa vật lý, hủy bằng VOIDED)';

CREATE INDEX idx_payment_charge ON payment_transactions (household_charge_id, status);
CREATE INDEX idx_payment_paid_at ON payment_transactions (paid_at);
CREATE INDEX idx_payment_ref ON payment_transactions (reference_no);
