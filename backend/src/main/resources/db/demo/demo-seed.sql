-- ============================================================================
-- BlueMoon Apartment Management System - Dữ liệu mẫu phục vụ Demo (v1.0.0)
-- Tự động nạp bởi DemoSqlSeedRunner khi khởi động qua BlueMoon.exe (--app.demo-seed.enabled=true)
-- (--app.demo-seed.enabled=true). KHÔNG gán cứng cột id để AUTO_INCREMENT
-- tự tăng chuẩn xác, bảo đảm nhập thêm bản ghi khi demo không trùng khóa chính.
--
-- Placeholder được DemoSqlSeedRunner thay thế tự động trước khi thực thi:
--   {{BCRYPT:mat_khau}}   -> chuỗi băm BCrypt
--   {{NID_ENC:so_cccd}}   -> chuỗi hex X'...' mã hóa AES-256-GCM
--   {{NID_HASH:so_cccd}}  -> chuỗi hex HMAC-SHA256 (64 ký tự)
-- ============================================================================

-- 1. HRM: Bộ phận & Chức danh
INSERT INTO departments (code, name) VALUES ('BQT', 'Ban quản trị chung cư');
INSERT INTO departments (code, name) VALUES ('VHANH', 'Bộ phận Vận hành & Cư dân');
INSERT INTO departments (code, name) VALUES ('KTOAN', 'Bộ phận Kế toán & Tài chính');

INSERT INTO job_positions (code, name) VALUES ('TRUONG_BQT', 'Trưởng Ban quản trị');
INSERT INTO job_positions (code, name) VALUES ('QL_CUDAN', 'Cán bộ Quản lý cư dân');
INSERT INTO job_positions (code, name) VALUES ('KE_TOAN', 'Kế toán viên thu phí');

-- 2. HRM: Hồ sơ nhân sự vận hành
INSERT INTO employees (
    employee_code, full_name, date_of_birth,
    national_id_enc, national_id_hash, national_id_last4,
    phone, email, department_id, job_position_id, status, hired_on, created_at, updated_at
) VALUES (
    'NV001', 'Nguyễn Minh Quân', '1985-05-12',
    {{NID_ENC:001085000001}}, '{{NID_HASH:001085000001}}', '0001',
    '0901000001', 'quan.nm@bluemoon.vn',
    (SELECT id FROM departments WHERE code = 'BQT'),
    (SELECT id FROM job_positions WHERE code = 'TRUONG_BQT'),
    'WORKING', '2024-01-15', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO employees (
    employee_code, full_name, date_of_birth,
    national_id_enc, national_id_hash, national_id_last4,
    phone, email, department_id, job_position_id, status, hired_on, created_at, updated_at
) VALUES (
    'NV002', 'Trần Thu Hà', '1992-08-20',
    {{NID_ENC:001192000002}}, '{{NID_HASH:001192000002}}', '0002',
    '0901000002', 'ha.tt@bluemoon.vn',
    (SELECT id FROM departments WHERE code = 'VHANH'),
    (SELECT id FROM job_positions WHERE code = 'QL_CUDAN'),
    'WORKING', '2024-03-01', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO employees (
    employee_code, full_name, date_of_birth,
    national_id_enc, national_id_hash, national_id_last4,
    phone, email, department_id, job_position_id, status, hired_on, created_at, updated_at
) VALUES (
    'NV003', 'Lê Hoàng Nam', '1994-11-05',
    {{NID_ENC:001094000003}}, '{{NID_HASH:001094000003}}', '0003',
    '0901000003', 'nam.lh@bluemoon.vn',
    (SELECT id FROM departments WHERE code = 'KTOAN'),
    (SELECT id FROM job_positions WHERE code = 'KE_TOAN'),
    'WORKING', '2024-04-10', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 3. AAS: Cập nhật admin sẵn sàng đăng nhập demo & tạo tài khoản quanly, ketoan
UPDATE user_accounts
SET full_name = 'Nguyễn Minh Quân (Admin)',
    phone = '0901000001',
    email = 'admin@bluemoon.vn',
    must_change_password = FALSE,
    employee_id = (SELECT id FROM employees WHERE employee_code = 'NV001'),
    updated_at = CURRENT_TIMESTAMP
WHERE username = 'admin';

INSERT INTO user_accounts (
    username, password_hash, full_name, phone, email,
    role, status, must_change_password, failed_login_count, employee_id, created_at, updated_at
) VALUES (
    'quanly', '{{BCRYPT:Demo@12345}}', 'Trần Thu Hà', '0901000002', 'ha.tt@bluemoon.vn',
    'RESIDENT_MANAGER', 'ACTIVE', FALSE, 0,
    (SELECT id FROM employees WHERE employee_code = 'NV002'),
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO user_accounts (
    username, password_hash, full_name, phone, email,
    role, status, must_change_password, failed_login_count, employee_id, created_at, updated_at
) VALUES (
    'ketoan', '{{BCRYPT:Demo@12345}}', 'Lê Hoàng Nam', '0901000003', 'nam.lh@bluemoon.vn',
    'ACCOUNTANT', 'ACTIVE', FALSE, 0,
    (SELECT id FROM employees WHERE employee_code = 'NV003'),
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 4. HOM: Danh mục căn hộ (3 căn đã có hộ + 2 căn trống B1501, K101 để demo thêm hộ mới)
INSERT INTO units (unit_code, unit_type, floor_number, area_m2, is_active, created_at, updated_at)
VALUES ('A1201', 'APARTMENT', 12, 85.50, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO units (unit_code, unit_type, floor_number, area_m2, is_active, created_at, updated_at)
VALUES ('A1202', 'APARTMENT', 12, 72.00, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO units (unit_code, unit_type, floor_number, area_m2, is_active, created_at, updated_at)
VALUES ('B1501', 'APARTMENT', 15, 96.00, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO units (unit_code, unit_type, floor_number, area_m2, is_active, created_at, updated_at)
VALUES ('P3001', 'PENTHOUSE', 30, 180.00, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO units (unit_code, unit_type, floor_number, area_m2, is_active, created_at, updated_at)
VALUES ('K101', 'KIOSK', 1, 45.00, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Chủ sở hữu căn hộ (UnitParty)
INSERT INTO unit_parties (
    unit_id, party_role, full_name, national_id_enc, national_id_hash, national_id_last4,
    phone, email, valid_from, created_at, updated_at
) VALUES (
    (SELECT id FROM units WHERE unit_code = 'A1201'), 'OWNER', 'Phạm Văn Hùng',
    {{NID_ENC:001085001201}}, '{{NID_HASH:001085001201}}', '1201',
    '0912001201', 'hung.pv@example.com', '2024-06-01', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO unit_parties (
    unit_id, party_role, full_name, national_id_enc, national_id_hash, national_id_last4,
    phone, email, valid_from, created_at, updated_at
) VALUES (
    (SELECT id FROM units WHERE unit_code = 'A1202'), 'OWNER', 'Nguyễn Thị Lan',
    {{NID_ENC:001188001202}}, '{{NID_HASH:001188001202}}', '1202',
    '0912001202', 'lan.nt@example.com', '2025-01-10', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO unit_parties (
    unit_id, party_role, full_name, national_id_enc, national_id_hash, national_id_last4,
    phone, email, valid_from, created_at, updated_at
) VALUES (
    (SELECT id FROM units WHERE unit_code = 'P3001'), 'OWNER', 'Đỗ Quang Minh',
    {{NID_ENC:001079003001}}, '{{NID_HASH:001079003001}}', '3001',
    '0912003001', 'minh.dq@example.com', '2024-09-01', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 5. HOM: Hộ gia đình, Nhân khẩu, Thành viên, Chủ hộ & Tạm trú sắp hết hạn
INSERT INTO households (household_code, unit_id, status, started_on, created_at, updated_at)
VALUES ('HH-A1201', (SELECT id FROM units WHERE unit_code = 'A1201'), 'ACTIVE', '2024-06-01', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO households (household_code, unit_id, status, started_on, created_at, updated_at)
VALUES ('HH-A1202', (SELECT id FROM units WHERE unit_code = 'A1202'), 'ACTIVE', '2025-01-10', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO households (household_code, unit_id, status, started_on, created_at, updated_at)
VALUES ('HH-P3001', (SELECT id FROM units WHERE unit_code = 'P3001'), 'ACTIVE', '2024-09-01', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Nhân khẩu
INSERT INTO residents (
    full_name, date_of_birth, gender, national_id_enc, national_id_hash, national_id_last4,
    hometown, occupation, phone, email, lifecycle_status, created_at, updated_at
) VALUES (
    'Phạm Văn Hùng', '1985-03-15', 'MALE',
    {{NID_ENC:001085001201}}, '{{NID_HASH:001085001201}}', '1201',
    'Hà Nội', 'Kỹ sư xây dựng', '0912001201', 'hung.pv@example.com', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO residents (
    full_name, date_of_birth, gender, national_id_enc, national_id_hash, national_id_last4,
    hometown, occupation, phone, email, lifecycle_status, created_at, updated_at
) VALUES (
    'Hoàng Thị Mai', '1987-07-22', 'FEMALE',
    {{NID_ENC:001187001211}}, '{{NID_HASH:001187001211}}', '1211',
    'Hải Phòng', 'Giáo viên', '0912001211', 'mai.ht@example.com', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO residents (
    full_name, date_of_birth, gender, national_id_enc, national_id_hash, national_id_last4,
    hometown, occupation, phone, email, lifecycle_status, created_at, updated_at
) VALUES (
    'Nguyễn Thị Lan', '1988-10-04', 'FEMALE',
    {{NID_ENC:001188001202}}, '{{NID_HASH:001188001202}}', '1202',
    'Nam Định', 'Nhân viên ngân hàng', '0912001202', 'lan.nt@example.com', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO residents (
    full_name, date_of_birth, gender, national_id_enc, national_id_hash, national_id_last4,
    hometown, occupation, phone, email, lifecycle_status, created_at, updated_at
) VALUES (
    'Nguyễn Minh Đức', '2002-02-18', 'MALE',
    {{NID_ENC:001202001222}}, '{{NID_HASH:001202001222}}', '1222',
    'Nam Định', 'Sinh viên', '0912001222', 'duc.nm@example.com', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO residents (
    full_name, date_of_birth, gender, national_id_enc, national_id_hash, national_id_last4,
    hometown, occupation, phone, email, lifecycle_status, created_at, updated_at
) VALUES (
    'Đỗ Quang Minh', '1979-12-09', 'MALE',
    {{NID_ENC:001079003001}}, '{{NID_HASH:001079003001}}', '3001',
    'Hà Nội', 'Giám đốc doanh nghiệp', '0912003001', 'minh.dq@example.com', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- Thành viên hộ
INSERT INTO household_memberships (household_id, resident_id, relationship_to_head, residence_type, joined_on)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-A1201'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001085001201}}'),
    'Chủ hộ', 'PERMANENT_RESIDENCE', '2024-06-01'
);

INSERT INTO household_memberships (household_id, resident_id, relationship_to_head, residence_type, joined_on)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-A1201'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001187001211}}'),
    'Vợ', 'PERMANENT_RESIDENCE', '2024-06-01'
);

INSERT INTO household_memberships (household_id, resident_id, relationship_to_head, residence_type, joined_on)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-A1202'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001188001202}}'),
    'Chủ hộ', 'PERMANENT_RESIDENCE', '2025-01-10'
);

INSERT INTO household_memberships (household_id, resident_id, relationship_to_head, residence_type, joined_on)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-A1202'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001202001222}}'),
    'Em trai', 'TEMPORARY_RESIDENCE', '2026-06-01'
);

INSERT INTO household_memberships (household_id, resident_id, relationship_to_head, residence_type, joined_on)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-P3001'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001079003001}}'),
    'Chủ hộ', 'PERMANENT_RESIDENCE', '2024-09-01'
);

-- Chủ hộ hiện hành
INSERT INTO household_head_assignments (household_id, resident_id, from_date, changed_by, reason)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-A1201'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001085001201}}'),
    '2024-06-01', 'quanly', 'Khởi tạo hộ gia đình'
);

INSERT INTO household_head_assignments (household_id, resident_id, from_date, changed_by, reason)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-A1202'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001188001202}}'),
    '2025-01-10', 'quanly', 'Khởi tạo hộ gia đình'
);

INSERT INTO household_head_assignments (household_id, resident_id, from_date, changed_by, reason)
VALUES (
    (SELECT id FROM households WHERE household_code = 'HH-P3001'),
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001079003001}}'),
    '2024-09-01', 'quanly', 'Khởi tạo hộ gia đình'
);

-- Tạm trú sắp hết hạn (để demo tab Cảnh báo UC-HOM-009)
INSERT INTO temporary_residences (membership_id, start_date, end_date, note)
VALUES (
    (SELECT hm.id FROM household_memberships hm
     JOIN residents r ON hm.resident_id = r.id
     WHERE r.national_id_hash = '{{NID_HASH:001202001222}}' AND hm.left_on IS NULL),
    '2026-06-01', '2026-12-15', 'Tạm trú học đại học (sắp hết hạn)'
);

-- Lịch sử biến động nhân khẩu mẫu (UC-HOM-008)
INSERT INTO resident_histories (resident_id, household_id, event_type, old_value, new_value, occurred_on, recorded_by, created_at)
VALUES (
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001085001201}}'),
    (SELECT id FROM households WHERE household_code = 'HH-A1201'),
    'JOINED_HOUSEHOLD', NULL, 'Đăng ký chủ hộ HH-A1201 (căn A1201)', '2024-06-01', 'quanly', CURRENT_TIMESTAMP
);

INSERT INTO resident_histories (resident_id, household_id, event_type, old_value, new_value, occurred_on, recorded_by, created_at)
VALUES (
    (SELECT id FROM residents WHERE national_id_hash = '{{NID_HASH:001202001222}}'),
    (SELECT id FROM households WHERE household_code = 'HH-A1202'),
    'TEMP_RESIDENCE_RECORDED', NULL, 'Tạm trú từ 2026-06-01 đến 2026-12-15', '2026-06-01', 'quanly', CURRENT_TIMESTAMP
);

-- 6. FIN: Chính sách tính phí (UC-FIN-002)
INSERT INTO fee_policies (
    fee_type_id, calculation_method, unit_price, billing_cycle, unit_type,
    effective_from, effective_to, note, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'SVC'), 'PER_AREA', 8000.00, 'MONTHLY', NULL,
    '2026-01-01', NULL, 'Phí dịch vụ chung cư chuẩn 2026 (áp dụng mọi loại căn hộ)', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO fee_policies (
    fee_type_id, calculation_method, unit_price, billing_cycle, unit_type,
    effective_from, effective_to, note, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'MGMT'), 'PER_AREA', 7000.00, 'MONTHLY', 'APARTMENT',
    '2026-01-01', NULL, 'Phí quản lý căn hộ tiêu chuẩn BlueMoon', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO fee_policies (
    fee_type_id, calculation_method, unit_price, billing_cycle, unit_type,
    effective_from, effective_to, note, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'MGMT'), 'PER_AREA', 12000.00, 'MONTHLY', 'PENTHOUSE',
    '2026-01-01', NULL, 'Phí quản lý tầng Penthouse', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO fee_policies (
    fee_type_id, calculation_method, unit_price, billing_cycle, unit_type, vehicle_type_code,
    effective_from, effective_to, note, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'PRK'), 'PER_VEHICLE', 70000.00, 'MONTHLY', NULL, 'MOTORBIKE',
    '2026-01-01', NULL, 'Phí gửi xe máy tiêu chuẩn', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
), (
    (SELECT id FROM fee_types WHERE code = 'PRK'), 'PER_VEHICLE', 1200000.00, 'MONTHLY', NULL, 'CAR',
    '2026-01-01', NULL, 'Phí gửi ô tô tiêu chuẩn', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO fee_policies (
    fee_type_id, calculation_method, unit_price, billing_cycle, unit_type,
    effective_from, effective_to, note, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'DONATE'), 'MANUAL_AMOUNT', 0.00, 'PER_CAMPAIGN', NULL,
    '2026-01-01', NULL, 'Đóng góp tự nguyện nhập số tiền khi thu', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 7. FIN: Kỳ thu định kỳ & Đợt vận động đóng góp (UC-FIN-003)
INSERT INTO collection_periods (
    fee_type_id, code, name, start_date, end_date, due_date,
    status, default_amount, description, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'SVC'),
    'SVC-2026-12', 'Phí dịch vụ tháng 12/2026', '2026-12-01', '2026-12-31', '2026-12-25',
    'OPEN', NULL, 'Kỳ thu phí dịch vụ bắt buộc tháng 12/2026', 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO collection_periods (
    fee_type_id, code, name, start_date, end_date, due_date,
    status, default_amount, description, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM fee_types WHERE code = 'DONATE'),
    'DON-2026-12', 'Quỹ Vì người nghèo tháng 12/2026', '2026-12-01', '2026-12-31', '2026-12-31',
    'OPEN', 0.00, 'Đợt vận động đóng góp tự nguyện phối hợp Tổ dân phố', 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 8. FIN: Nghĩa vụ thu kèm Snapshot (UC-FIN-004: 1 PAID, 1 PARTIAL, 1 UNPAID + 1 DONATE PAID)
INSERT INTO household_charges (
    collection_period_id, fee_type_id, household_id, household_code, unit_id, unit_code, unit_type,
    fee_policy_id, calculation_method, unit_price_snapshot, area_m2_snapshot, quantity_snapshot,
    amount_due, amount_paid, overpaid_amount, status, note, version, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM collection_periods WHERE code = 'SVC-2026-12'),
    (SELECT id FROM fee_types WHERE code = 'SVC'),
    (SELECT id FROM households WHERE household_code = 'HH-A1201'), 'HH-A1201',
    (SELECT id FROM units WHERE unit_code = 'A1201'), 'A1201', 'APARTMENT',
    (SELECT id FROM fee_policies WHERE fee_type_id = (SELECT id FROM fee_types WHERE code = 'SVC') AND unit_type IS NULL),
    'PER_AREA', 8000.00, 85.50, 85.50,
    684000.00, 684000.00, 0.00, 'PAID', 'Đã thanh toán đủ kỳ 12/2026', 1, 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO household_charges (
    collection_period_id, fee_type_id, household_id, household_code, unit_id, unit_code, unit_type,
    fee_policy_id, calculation_method, unit_price_snapshot, area_m2_snapshot, quantity_snapshot,
    amount_due, amount_paid, overpaid_amount, status, note, version, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM collection_periods WHERE code = 'SVC-2026-12'),
    (SELECT id FROM fee_types WHERE code = 'SVC'),
    (SELECT id FROM households WHERE household_code = 'HH-A1202'), 'HH-A1202',
    (SELECT id FROM units WHERE unit_code = 'A1202'), 'A1202', 'APARTMENT',
    (SELECT id FROM fee_policies WHERE fee_type_id = (SELECT id FROM fee_types WHERE code = 'SVC') AND unit_type IS NULL),
    'PER_AREA', 8000.00, 72.00, 72.00,
    576000.00, 300000.00, 0.00, 'PARTIAL', 'Đã thanh toán một phần, còn nợ 276.000 đ', 1, 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO household_charges (
    collection_period_id, fee_type_id, household_id, household_code, unit_id, unit_code, unit_type,
    fee_policy_id, calculation_method, unit_price_snapshot, area_m2_snapshot, quantity_snapshot,
    amount_due, amount_paid, overpaid_amount, status, note, version, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM collection_periods WHERE code = 'SVC-2026-12'),
    (SELECT id FROM fee_types WHERE code = 'SVC'),
    (SELECT id FROM households WHERE household_code = 'HH-P3001'), 'HH-P3001',
    (SELECT id FROM units WHERE unit_code = 'P3001'), 'P3001', 'PENTHOUSE',
    (SELECT id FROM fee_policies WHERE fee_type_id = (SELECT id FROM fee_types WHERE code = 'SVC') AND unit_type IS NULL),
    'PER_AREA', 8000.00, 180.00, 180.00,
    1440000.00, 0.00, 0.00, 'UNPAID', 'Chưa thanh toán kỳ 12/2026', 0, 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO household_charges (
    collection_period_id, fee_type_id, household_id, household_code, unit_id, unit_code, unit_type,
    fee_policy_id, calculation_method, unit_price_snapshot, area_m2_snapshot, quantity_snapshot,
    amount_due, amount_paid, overpaid_amount, status, note, version, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM collection_periods WHERE code = 'DON-2026-12'),
    (SELECT id FROM fee_types WHERE code = 'DONATE'),
    (SELECT id FROM households WHERE household_code = 'HH-A1201'), 'HH-A1201',
    (SELECT id FROM units WHERE unit_code = 'A1201'), 'A1201', 'APARTMENT',
    (SELECT id FROM fee_policies WHERE fee_type_id = (SELECT id FROM fee_types WHERE code = 'DONATE')),
    'MANUAL_AMOUNT', 0.00, 85.50, 1.00,
    200000.00, 200000.00, 0.00, 'PAID', 'Ủng hộ Quỹ Vì người nghèo', 1, 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 9. FIN: Giao dịch thanh toán mẫu (UC-FIN-005)
INSERT INTO payment_transactions (
    household_charge_id, receipt_code, amount_received, amount_applied, overpaid_amount,
    payment_method, paid_at, payer_name, reference_no, note, status, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM household_charges WHERE household_code = 'HH-A1201'
      AND collection_period_id = (SELECT id FROM collection_periods WHERE code = 'SVC-2026-12')),
    'PT-2026-000001', 684000.00, 684000.00, 0.00,
    'BANK_TRANSFER', CURRENT_TIMESTAMP, 'Phạm Văn Hùng', 'VCB-20261205-001',
    'Chuyển khoản đủ phí dịch vụ T12/2026', 'POSTED', 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO payment_transactions (
    household_charge_id, receipt_code, amount_received, amount_applied, overpaid_amount,
    payment_method, paid_at, payer_name, reference_no, note, status, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM household_charges WHERE household_code = 'HH-A1202'
      AND collection_period_id = (SELECT id FROM collection_periods WHERE code = 'SVC-2026-12')),
    'PT-2026-000002', 300000.00, 300000.00, 0.00,
    'CASH', CURRENT_TIMESTAMP, 'Nguyễn Thị Lan', NULL,
    'Nộp tiền mặt đợt 1 phí dịch vụ T12/2026', 'POSTED', 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

INSERT INTO payment_transactions (
    household_charge_id, receipt_code, amount_received, amount_applied, overpaid_amount,
    payment_method, paid_at, payer_name, reference_no, note, status, created_by, created_at, updated_at
) VALUES (
    (SELECT id FROM household_charges WHERE household_code = 'HH-A1201'
      AND collection_period_id = (SELECT id FROM collection_periods WHERE code = 'DON-2026-12')),
    'PT-2026-000003', 200000.00, 200000.00, 0.00,
    'CASH', CURRENT_TIMESTAMP, 'Hoàng Thị Mai', NULL,
    'Đóng góp tự nguyện Quỹ Vì người nghèo', 'POSTED', 'ketoan', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 10. AAS: Nhật ký thao tác mẫu (UC-AAS-004)
INSERT INTO audit_logs (actor_id, actor_username, actor_role, action_type, target_type, target_id, details, client_ip, created_at)
VALUES (
    (SELECT id FROM user_accounts WHERE username = 'admin'), 'admin', 'ADMIN',
    'POLICY_CREATED', 'FEE_POLICY', '1',
    'Khởi tạo chính sách phí dịch vụ 8.000 đ/m² và phí quản lý 7.000 đ/m² năm 2026', '127.0.0.1', CURRENT_TIMESTAMP
);

INSERT INTO audit_logs (actor_id, actor_username, actor_role, action_type, target_type, target_id, details, client_ip, created_at)
VALUES (
    (SELECT id FROM user_accounts WHERE username = 'ketoan'), 'ketoan', 'ACCOUNTANT',
    'PAYMENT_RECORDED', 'PAYMENT_TRANSACTION', 'PT-2026-000001',
    'Thu đủ 684.000 đ phí dịch vụ tháng 12/2026 căn hộ A1201 (HH-A1201)', '127.0.0.1', CURRENT_TIMESTAMP
);
