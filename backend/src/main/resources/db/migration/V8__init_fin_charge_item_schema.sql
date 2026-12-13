-- ============================================================
-- V8__init_fin_charge_item_schema.sql
-- BlueMoon - FIN: dòng chi tiết nghĩa vụ thu theo từng phương tiện (phí gửi xe)
-- UC-FIN-004 LC1, UC-FIN-008 (chi tiết từng biển số), BR-FIN-005, BR-PRK-004
-- Lưu ý: nếu nhánh khác đã dùng V8, đổi số phiên bản cho khớp trước khi merge.
-- ============================================================

CREATE TABLE IF NOT EXISTS charge_items (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    charge_id           BIGINT        NOT NULL,
    vehicle_id          BIGINT        NOT NULL,
    registration_id     BIGINT        NULL,
    plate_number        VARCHAR(20)   NOT NULL,
    vehicle_type_code   VARCHAR(30)   NOT NULL,
    unit_price_snapshot DECIMAL(15,2) NOT NULL,
    amount              DECIMAL(15,2) NOT NULL,
    created_at          DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_charge_items_charge
        FOREIGN KEY (charge_id) REFERENCES household_charges (id) ON DELETE RESTRICT,
    CONSTRAINT chk_charge_items_amount CHECK (unit_price_snapshot >= 0 AND amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Chi tiết nghĩa vụ thu theo từng phương tiện';

CREATE INDEX idx_charge_items_charge ON charge_items (charge_id);
CREATE INDEX idx_charge_items_vehicle ON charge_items (vehicle_id);
