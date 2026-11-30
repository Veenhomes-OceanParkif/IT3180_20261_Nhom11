-- V3__init_hrm_schema.sql
-- HRM Module (Sprint 1) - UC-HRM-001, BR-HRM-001..002

CREATE TABLE IF NOT EXISTS departments (
    id   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(30)     NOT NULL,
    name VARCHAR(100)    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_departments_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Danh mục bộ phận';

CREATE TABLE IF NOT EXISTS job_positions (
    id   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(30)     NOT NULL,
    name VARCHAR(100)    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_job_positions_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Danh mục chức danh';

CREATE TABLE IF NOT EXISTS employees (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    employee_code     VARCHAR(20)     NOT NULL COMMENT 'Mã nhân viên, duy nhất (BR-HRM-001)',
    full_name         VARCHAR(150)    NOT NULL,
    date_of_birth     DATE            NOT NULL,
    national_id_enc   VARBINARY(128)  NOT NULL COMMENT 'AES-256-GCM: IV 12B + ciphertext',
    national_id_hash  CHAR(64)        NOT NULL COMMENT 'HMAC-SHA256 hex, duy nhất (BR-HRM-001)',
    national_id_last4 CHAR(4)         NULL,
    phone             CHAR(10)        NOT NULL COMMENT 'Đúng 10 chữ số',
    email             VARCHAR(150)    NULL,
    department_id     BIGINT UNSIGNED NOT NULL,
    job_position_id   BIGINT UNSIGNED NOT NULL,
    status            ENUM('WORKING','ON_LEAVE','RESIGNED') NOT NULL DEFAULT 'WORKING',
    hired_on          DATE            NULL,
    created_at        DATETIME(3)     NOT NULL,
    updated_at        DATETIME(3)     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_employees_employee_code (employee_code),
    UNIQUE KEY uq_employees_national_id_hash (national_id_hash),
    CONSTRAINT fk_employees_department
        FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_employees_job_position
        FOREIGN KEY (job_position_id) REFERENCES job_positions (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Hồ sơ nhân sự';
CREATE INDEX idx_employees_full_name ON employees (full_name);