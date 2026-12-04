-- ============================================================
-- V2__init_hom_schema.sql
-- BlueMoon Apartment Management System - HOM Module (Sprint 1)
-- UC-HOM-001..007, BR-HOM-001..013
-- MySQL 8.0 / Flyway Migration
-- Ghi chú: cột CCCD lưu national_id_enc (AES-256-GCM: IV 12B + ciphertext),
--          national_id_hash (HMAC-SHA256 hex 64 ký tự), national_id_last4.
-- ============================================================

CREATE TABLE IF NOT EXISTS units (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    unit_code     VARCHAR(20)   NOT NULL COMMENT 'Mã căn hộ (BR-HOM-001)',
    unit_type     VARCHAR(20)   NOT NULL COMMENT 'APARTMENT | PENTHOUSE | KIOSK',
    floor_number  INT           NOT NULL,
    area_m2       DECIMAL(10,2) NOT NULL COMMENT 'Diện tích > 0 (BR-HOM-002)',
    is_active     BOOLEAN       NOT NULL DEFAULT TRUE COMMENT 'FALSE = ngừng sử dụng (xóa mềm)',
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_units_unit_code (unit_code),
    CONSTRAINT chk_units_type CHECK (unit_type IN ('APARTMENT', 'PENTHOUSE', 'KIOSK')),
    CONSTRAINT chk_units_area CHECK (area_m2 > 0),
    CONSTRAINT chk_units_floor CHECK (floor_number > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Căn hộ / Unit';
CREATE INDEX idx_units_floor ON units (floor_number);

CREATE TABLE IF NOT EXISTS unit_parties (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    unit_id           BIGINT       NOT NULL,
    party_role        VARCHAR(30)  NOT NULL COMMENT 'OWNER | TENANT_REPRESENTATIVE',
    full_name         VARCHAR(150) NOT NULL,
    national_id_enc   VARBINARY(128) NULL,
    national_id_hash  VARCHAR(64)  NULL,
    national_id_last4 VARCHAR(4)   NULL,
    phone             VARCHAR(15)  NULL,
    email             VARCHAR(150) NULL,
    valid_from        DATE         NOT NULL,
    valid_to          DATE         NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_unit_parties_unit FOREIGN KEY (unit_id) REFERENCES units (id) ON DELETE RESTRICT,
    CONSTRAINT chk_unit_parties_role CHECK (party_role IN ('OWNER', 'TENANT_REPRESENTATIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Chủ sở hữu / đại diện thuê';
CREATE INDEX idx_unit_parties_unit_role ON unit_parties (unit_id, party_role);
CREATE INDEX idx_unit_parties_hash ON unit_parties (national_id_hash);

CREATE TABLE IF NOT EXISTS households (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    household_code VARCHAR(30) NOT NULL,
    unit_id        BIGINT      NOT NULL,
    status         VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE | ENDED',
    started_on     DATE        NOT NULL,
    ended_on       DATE        NULL,
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    -- BR-HOM-003: mỗi Unit tối đa một hộ ACTIVE (NULL không vi phạm UNIQUE)
    active_unit_id BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN unit_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_households_code (household_code),
    UNIQUE KEY uq_households_active_unit (active_unit_id),
    CONSTRAINT fk_households_unit FOREIGN KEY (unit_id) REFERENCES units (id) ON DELETE RESTRICT,
    CONSTRAINT chk_households_status CHECK (status IN ('ACTIVE', 'ENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Hộ gia đình';
CREATE INDEX idx_households_unit ON households (unit_id);

CREATE TABLE IF NOT EXISTS residents (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    full_name         VARCHAR(150) NOT NULL,
    date_of_birth     DATE         NOT NULL,
    gender            VARCHAR(10)  NOT NULL COMMENT 'MALE | FEMALE | OTHER',
    national_id_enc   VARBINARY(128) NULL,
    national_id_hash  VARCHAR(64)  NULL,
    national_id_last4 VARCHAR(4)   NULL,
    hometown          VARCHAR(150) NULL,
    occupation        VARCHAR(100) NULL,
    phone             VARCHAR(15)  NULL,
    email             VARCHAR(150) NULL,
    lifecycle_status  VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE | MOVED_OUT | DECEASED',
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_residents_national_id_hash (national_id_hash),
    CONSTRAINT chk_residents_gender CHECK (gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT chk_residents_lifecycle CHECK (lifecycle_status IN ('ACTIVE', 'MOVED_OUT', 'DECEASED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Nhân khẩu';
CREATE INDEX idx_residents_full_name ON residents (full_name);
CREATE INDEX idx_residents_lifecycle ON residents (lifecycle_status);

CREATE TABLE IF NOT EXISTS household_memberships (
    id                   BIGINT      NOT NULL AUTO_INCREMENT,
    household_id         BIGINT      NOT NULL,
    resident_id          BIGINT      NOT NULL,
    relationship_to_head VARCHAR(50) NOT NULL,
    residence_type       VARCHAR(30) NOT NULL DEFAULT 'PERMANENT_RESIDENCE' COMMENT 'PERMANENT_RESIDENCE | TEMPORARY_RESIDENCE | TEMPORARY_ABSENCE',
    joined_on            DATE        NOT NULL,
    left_on              DATE        NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_memberships_household FOREIGN KEY (household_id) REFERENCES households (id) ON DELETE RESTRICT,
    CONSTRAINT fk_memberships_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT chk_memberships_residence CHECK (residence_type IN ('PERMANENT_RESIDENCE', 'TEMPORARY_RESIDENCE', 'TEMPORARY_ABSENCE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Thành viên hộ';
CREATE INDEX idx_memberships_household ON household_memberships (household_id, left_on);
CREATE INDEX idx_memberships_resident ON household_memberships (resident_id, left_on);

CREATE TABLE IF NOT EXISTS household_head_assignments (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    household_id        BIGINT       NOT NULL,
    resident_id         BIGINT       NOT NULL,
    from_date           DATE         NOT NULL,
    to_date             DATE         NULL,
    changed_by          VARCHAR(50)  NOT NULL,
    reason              VARCHAR(255) NULL,
    -- BR-HOM-005: tối đa một chủ hộ hiệu lực / hộ
    active_household_id BIGINT GENERATED ALWAYS AS (CASE WHEN to_date IS NULL THEN household_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_head_active_household (active_household_id),
    CONSTRAINT fk_head_household FOREIGN KEY (household_id) REFERENCES households (id) ON DELETE RESTRICT,
    CONSTRAINT fk_head_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Lịch sử chủ hộ';
CREATE INDEX idx_head_household ON household_head_assignments (household_id, from_date);

CREATE TABLE IF NOT EXISTS temporary_residences (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    membership_id BIGINT       NOT NULL,
    start_date    DATE         NOT NULL,
    end_date      DATE         NOT NULL,
    note          VARCHAR(255) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_temp_res_membership FOREIGN KEY (membership_id) REFERENCES household_memberships (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Tạm trú';
CREATE INDEX idx_temp_res_end ON temporary_residences (end_date);

CREATE TABLE IF NOT EXISTS temporary_absences (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    membership_id     BIGINT       NOT NULL,
    reason            VARCHAR(255) NOT NULL,
    start_date        DATE         NOT NULL,
    expected_end_date DATE         NOT NULL,
    actual_end_date   DATE         NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_temp_abs_membership FOREIGN KEY (membership_id) REFERENCES household_memberships (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Tạm vắng';
CREATE INDEX idx_temp_abs_end ON temporary_absences (expected_end_date);

CREATE TABLE IF NOT EXISTS resident_histories (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    resident_id  BIGINT      NOT NULL,
    household_id BIGINT      NULL,
    event_type   VARCHAR(40) NOT NULL,
    old_value    TEXT        NULL,
    new_value    TEXT        NULL,
    occurred_on  DATE        NOT NULL,
    recorded_by  VARCHAR(50) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_history_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_history_household FOREIGN KEY (household_id) REFERENCES households (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Lịch sử biến động nhân khẩu (UC-HOM-008 Sprint 2)';
CREATE INDEX idx_history_resident_date ON resident_histories (resident_id, occurred_on);
CREATE INDEX idx_history_occurred_on ON resident_histories (occurred_on);
