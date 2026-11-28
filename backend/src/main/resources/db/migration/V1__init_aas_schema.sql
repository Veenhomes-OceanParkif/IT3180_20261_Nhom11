-- ============================================================
-- V1__init_aas_schema.sql
-- BlueMoon Apartment Management System - AAS Module
-- Sprint 1 - WBS 2.1.1 & 2.1.2
-- MySQL 8.0 / Flyway Migration
-- ============================================================

-- ============================================================
-- Bảng: user_accounts
-- UC-AAS-001, UC-AAS-002, UC-AAS-003
-- ============================================================
CREATE TABLE IF NOT EXISTS user_accounts (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    username            VARCHAR(50)     NOT NULL COMMENT 'Tên đăng nhập (3-50 ký tự, không dấu cách)',
    password_hash       VARCHAR(255)    NOT NULL COMMENT 'Mật khẩu băm BCrypt, không lưu plaintext',
    full_name           VARCHAR(150)    NOT NULL COMMENT 'Họ và tên đầy đủ',
    phone               VARCHAR(20)     NULL COMMENT 'Số điện thoại (10 chữ số)',
    email               VARCHAR(150)    NULL COMMENT 'Địa chỉ email hợp lệ',
    role                VARCHAR(30)     NOT NULL COMMENT 'ADMIN | ACCOUNTANT | RESIDENT_MANAGER',
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE | LOCKED | DISABLED',
    must_change_password BOOLEAN        NOT NULL DEFAULT TRUE COMMENT 'Bắt buộc đổi mật khẩu (BR-AAS-004)',
    failed_login_count  INT             NOT NULL DEFAULT 0 COMMENT 'Số lần đăng nhập sai liên tiếp',
    locked_until        DATETIME(6)     NULL COMMENT 'Mốc hết khóa tạm thời 15 phút',
    last_login_at       DATETIME(6)     NULL COMMENT 'Thời điểm đăng nhập gần nhất',
    employee_id         BIGINT          NULL COMMENT 'Liên kết 1-1 tùy chọn với hồ sơ nhân sự HRM (FR-HRM-003)',
    created_at          DATETIME(6)     NOT NULL,
    updated_at          DATETIME(6)     NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uq_user_accounts_username (username),
    UNIQUE KEY uq_user_accounts_employee_id (employee_id),
    CONSTRAINT chk_user_role CHECK (role IN ('ADMIN', 'ACCOUNTANT', 'RESIDENT_MANAGER')),
    CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED'))
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
  COMMENT='Tài khoản hệ thống nội bộ BQT chung cư BlueMoon';

-- Index hỗ trợ tra cứu nhanh
CREATE INDEX idx_user_accounts_role ON user_accounts (role);
CREATE INDEX idx_user_accounts_status ON user_accounts (status);
CREATE INDEX idx_user_accounts_employee_id ON user_accounts (employee_id);

-- ============================================================
-- Bảng: audit_logs
-- Append-only / Bất biến (FR-AAS-008, BR-AAS-006, NFR-AUD-001)
-- Sẵn sàng cho UC-AAS-004 ở Sprint 2 (WBS 3.1.1)
-- ============================================================
CREATE TABLE IF NOT EXISTS audit_logs (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    actor_id        BIGINT          NULL COMMENT 'NULL nếu login thất bại với username không tồn tại',
    actor_username  VARCHAR(50)     NOT NULL COMMENT 'Username người thực hiện',
    actor_role      VARCHAR(30)     NULL COMMENT 'Role tại thời điểm thực hiện',
    action_type     VARCHAR(50)     NOT NULL COMMENT 'Loại hành động (xem danh mục chuẩn)',
    target_type     VARCHAR(50)     NULL COMMENT 'Đối tượng bị tác động: USER_ACCOUNT, SYSTEM, ...',
    target_id       VARCHAR(100)    NULL COMMENT 'ID đối tượng bị tác động',
    details         TEXT            NULL COMMENT 'Chi tiết thay đổi dạng JSON/text. KHÔNG ghi mật khẩu',
    client_ip       VARCHAR(45)     NULL COMMENT 'Địa chỉ IP client (hỗ trợ IPv6)',
    created_at      DATETIME(6)     NOT NULL COMMENT 'Thời điểm ghi log (UTC+7)',

    PRIMARY KEY (id)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
  COMMENT='Nhật ký kiểm toán bất biến – Append-only. Không UPDATE/DELETE';

-- Index sẵn sàng cho Sprint 2 (UC-AAS-004 – tra cứu, lọc, xuất Excel)
CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at);
CREATE INDEX idx_audit_logs_actor_username ON audit_logs (actor_username);
CREATE INDEX idx_audit_logs_action_type ON audit_logs (action_type);
CREATE INDEX idx_audit_logs_actor_id ON audit_logs (actor_id);
CREATE INDEX idx_audit_logs_target_type_id ON audit_logs (target_type, target_id(50));
