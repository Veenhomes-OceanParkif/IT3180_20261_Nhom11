# Sprint 1 UAT Test Plan – Hệ thống Quản lý Chung cư BlueMoon
## Milestone 1 – First UAT Checklist
**Dự án:** IT3180 – Nhóm 11 | **Sprint:** 1 | **Người phụ trách:** Mai Hoàng Sơn  
**Phiên bản SRS:** 1.0 | **Ngày tạo:** 2026-11-28  
**Phạm vi UC:** UC-AAS-001, UC-AAS-002, UC-AAS-003 (AAS module)

---

## 1. Môi trường kiểm thử

| Thông số        | Giá trị                                  |
|-----------------|------------------------------------------|
| Backend URL     | `http://localhost:8080`                  |
| Database        | MySQL 8.0 (hoặc H2 cho unit test)        |
| Auth scheme     | Bearer JWT (HS512)                       |
| Charset         | UTF-8                                    |
| Tool kiểm thử   | IntelliJ HTTP Client / Postman / curl    |

### Dữ liệu mẫu 3 vai trò

| Role             | Username        | Password (tạm) | Trạng thái sau tạo |
|------------------|-----------------|----------------|---------------------|
| ADMIN            | `admin`         | `Admin@12345`  | must_change_password=TRUE |
| ACCOUNTANT       | `accountant1`   | `Temp@12345`   | must_change_password=TRUE |
| RESIDENT_MANAGER | `resident_mgr1` | `Temp@12345`   | must_change_password=TRUE |

---

## 2. Kịch bản kiểm thử – UC-AAS-001: Đăng nhập

### TC-001-01: Đăng nhập thành công

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-001                                 |
| **AC**        | US-AAS-001-AC01                            |
| **Method**    | POST `/api/v1/auth/login`                  |
| **Precond**   | Tài khoản admin tồn tại, status=ACTIVE     |
| **Input**     | `{"username":"admin","password":"Admin@12345"}` |
| **Expected**  | HTTP 200, `data.accessToken` không rỗng, `data.user.role`="ADMIN", `data.user.mustChangePassword`=true |
| **Result**    | ☐ Pass / ☐ Fail                           |
| **Note**      |                                            |

### TC-001-02: Sai mật khẩu → thông báo chung (không lộ lý do)

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-001                                 |
| **AC**        | US-AAS-001-AC05                            |
| **Input**     | `{"username":"admin","password":"WrongPwd"}` |
| **Expected**  | HTTP 401, `message`="Tên đăng nhập hoặc mật khẩu không đúng" |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-001-03: Sai mật khẩu 5 lần liên tiếp → tài khoản LOCKED 15 phút

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-001                                 |
| **AC**        | US-AAS-001-AC02                            |
| **Steps**     | Gọi POST /auth/login 5 lần liên tiếp với mật khẩu sai |
| **Expected lần 5** | HTTP 423, `message` chứa "bị khóa tạm thời 15 phút" |
| **Expected lần 6** | HTTP 423, bị từ chối ngay không kiểm tra mật khẩu |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-001-04: Tài khoản DISABLED → 403 với hướng dẫn liên hệ ADMIN

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-001                                 |
| **AC**        | US-AAS-001-AC05                            |
| **Precond**   | Tài khoản đã bị DISABLED bởi ADMIN        |
| **Expected**  | HTTP 403, `message` chứa "vô hiệu hóa" và "quản trị viên" |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-001-05: Đăng xuất thành công

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-001 LC2                             |
| **Input**     | POST `/api/v1/auth/logout` với Bearer token hợp lệ |
| **Expected**  | HTTP 200, `message`="Đăng xuất thành công" |
| **Result**    | ☐ Pass / ☐ Fail                           |

---

## 3. Kịch bản kiểm thử – UC-AAS-002: Thông tin cá nhân & Đổi mật khẩu

### TC-002-01: Bắt buộc đổi mật khẩu trước khi dùng API khác

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-002 LC2                             |
| **AC**        | US-AAS-001-AC04                            |
| **Precond**   | Đăng nhập với must_change_password=true    |
| **Action**    | Gọi GET `/api/v1/admin/accounts`          |
| **Expected**  | HTTP 403, `message` chứa "phải đổi mật khẩu" |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-002-02: Đổi mật khẩu thành công → JWT mới mustChangePassword=false

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-002, FR-AAS-003, FR-AAS-004        |
| **Input**     | `{"currentPassword":"Admin@12345","newPassword":"Admin@New!2","confirmNewPassword":"Admin@New!2"}` |
| **Expected**  | HTTP 200, `data.user.mustChangePassword`=false, JWT mới được cấp |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-002-03: Mật khẩu mới < 8 ký tự → 400 Bad Request

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **AC**        | US-AAS-001-AC03                            |
| **Input**     | `newPassword`="Short1"                    |
| **Expected**  | HTTP 400, lỗi validation "ít nhất 8 ký tự" |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-002-04: Mật khẩu mới trùng mật khẩu cũ → 400

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **Input**     | `currentPassword`=`newPassword`=`confirmNewPassword` giống nhau |
| **Expected**  | HTTP 400, `message` chứa "phải khác"      |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-002-05: Xem thông tin cá nhân (GET /me)

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-002, FR-AAS-010                     |
| **Expected**  | HTTP 200, trả về id/username/fullName/role/status/mustChangePassword, KHÔNG có passwordHash |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-002-06: Cập nhật thông tin cá nhân (PUT /me)

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-002, FR-AAS-010                     |
| **Input**     | `{"fullName":"Tên Mới","phone":"0912345678","email":"test@bluemoon.vn"}` |
| **Expected**  | HTTP 200, dữ liệu được cập nhật đúng      |
| **Verify**    | Không thể sửa username, role, status qua PUT /me |
| **Result**    | ☐ Pass / ☐ Fail                           |

---

## 4. Kịch bản kiểm thử – UC-AAS-003: Quản lý tài khoản (ADMIN only)

### TC-003-01: Tạo tài khoản ACCOUNTANT mới

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-003, FR-AAS-005                     |
| **AC**        | US-AAS-002-AC01                            |
| **Input**     | `{"username":"accountant1","fullName":"Kế toán A","role":"ACCOUNTANT","temporaryPassword":"Temp@12345"}` |
| **Expected**  | HTTP 201, `data.mustChangePassword`=true, `data.status`="ACTIVE" |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-003-02: Tạo tài khoản trùng username → 409 Conflict

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **Expected**  | HTTP 409, `message` chứa "đã tồn tại"    |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-003-03: Non-ADMIN gọi POST /admin/accounts → 403

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **AC**        | US-AAS-002-AC02                            |
| **Precond**   | Dùng token ACCOUNTANT                     |
| **Expected**  | HTTP 403, `message` chứa "không có quyền", ghi Audit ACCESS_DENIED |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-003-04: Khóa tài khoản (DISABLED) và kích hoạt lại

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-003 LC2, FR-AAS-007                 |
| **AC**        | US-AAS-002-AC03                            |
| **Steps**     | PATCH /status với `status`="DISABLED" → xác nhận DISABLED; PATCH /status với `status`="ACTIVE" → xác nhận ACTIVE |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-003-05: Chặn DISABLED ADMIN ACTIVE cuối cùng (BR-AAS-007)

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **Expected**  | HTTP 400, `message` chứa "ADMIN duy nhất" |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-003-06: Mở khóa tài khoản LOCKED

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-003 LC3                             |
| **Steps**     | POST `/admin/accounts/{id}/unlock` sau khi account bị LOCKED |
| **Expected**  | HTTP 200, `data.status`="ACTIVE", failed_login_count=0 |
| **Result**    | ☐ Pass / ☐ Fail                           |

### TC-003-07: Đặt lại mật khẩu tạm thời

| Field         | Value                                      |
|---------------|--------------------------------------------|
| **UC**        | UC-AAS-003 LC4                             |
| **Input**     | `{"temporaryPassword":"NewTemp@789"}`     |
| **Expected**  | HTTP 200, must_change_password=true khi GET /admin/accounts/{id} |
| **Result**    | ☐ Pass / ☐ Fail                           |

---

## 5. Checklist phân quyền tích hợp

### RBAC Matrix – 3 vai trò

| Endpoint                             | ADMIN | ACCOUNTANT | RESIDENT_MANAGER |
|--------------------------------------|-------|------------|------------------|
| POST /auth/login                     | ✓ 200 | ✓ 200      | ✓ 200            |
| POST /auth/logout                    | ✓ 200 | ✓ 200      | ✓ 200            |
| GET /me                              | ✓ 200 | ✓ 200      | ✓ 200            |
| PUT /me                              | ✓ 200 | ✓ 200      | ✓ 200            |
| POST /me/change-password             | ✓ 200 | ✓ 200      | ✓ 200            |
| GET /admin/accounts                  | ✓ 200 | ✗ 403      | ✗ 403            |
| POST /admin/accounts                 | ✓ 201 | ✗ 403      | ✗ 403            |
| GET /admin/accounts/{id}             | ✓ 200 | ✗ 403      | ✗ 403            |
| PUT /admin/accounts/{id}             | ✓ 200 | ✗ 403      | ✗ 403            |
| PATCH /admin/accounts/{id}/status    | ✓ 200 | ✗ 403      | ✗ 403            |
| POST /admin/accounts/{id}/unlock     | ✓ 200 | ✗ 403      | ✗ 403            |
| POST /admin/accounts/{id}/reset-password | ✓ 200 | ✗ 403  | ✗ 403            |

> [!NOTE]
> Mọi request 403 phải đồng thời ghi Audit Log action_type=ACCESS_DENIED

### Checklist tích hợp với UC Sprint 1 khác

| Module/UC         | Hook AAS cần                              | Trạng thái |
|-------------------|-------------------------------------------|------------|
| UC-HOM-001..006   | AuditLogger interface (ghi log HOM)       | ☐ Kiểm tra |
| UC-HRM-001        | EmployeeExistenceChecker (hook HRM)       | ☐ Kiểm tra |
| FIN module        | AuditLogger interface (ghi log FIN)       | ☐ Kiểm tra |

---

## 6. Checklist Audit Log bất biến (US-AAS-002-AC04)

| Hành động               | action_type         | Bản ghi tồn tại trong DB? |
|-------------------------|---------------------|---------------------------|
| Đăng nhập thành công    | LOGIN               | ☐                         |
| Sai mật khẩu            | LOGIN_FAILED        | ☐                         |
| Đăng xuất               | LOGOUT              | ☐                         |
| Đổi mật khẩu            | PASSWORD_CHANGED    | ☐                         |
| Reset mật khẩu          | PASSWORD_RESET      | ☐                         |
| Tạo tài khoản           | ACCOUNT_CREATED     | ☐                         |
| Cập nhật tài khoản      | ACCOUNT_UPDATED     | ☐                         |
| Khóa tài khoản          | ACCOUNT_DISABLED    | ☐                         |
| Kích hoạt tài khoản     | ACCOUNT_ACTIVATED   | ☐                         |
| Mở khóa                 | ACCOUNT_UNLOCKED    | ☐                         |
| Từ chối quyền           | ACCESS_DENIED       | ☐                         |

**Kiểm chứng bất biến:** Xác nhận không có endpoint HTTP nào cho phép UPDATE/DELETE bản ghi audit_logs.

---

## 7. Kiểm tra phi chức năng (NFR)

| NFR            | Tiêu chí                                               | Kết quả |
|----------------|--------------------------------------------------------|---------|
| NFR-PERF-002   | Thời gian phản hồi /login và /change-password < 2 giây | ☐       |
| NFR-SEC-001    | Mọi mật khẩu trong DB là BCrypt hash (không plaintext) | ☐       |
| NFR-SEC-002    | JWT stateless, không lưu session server                | ☐       |
| NFR-USA-001    | Mọi thông báo lỗi tiếng Việt rõ ràng                  | ☐       |
| NFR-AUD-001    | Audit log bất biến – không có API sửa/xóa              | ☐       |
| BR-AAS-001     | Khởi tạo ADMIN mặc định khi DB trống                   | ☐       |
| BR-AAS-002     | BCrypt strength ≥ 10                                   | ☐       |
| BR-AAS-003     | Khóa tạm 15 phút sau 5 lần sai                        | ☐       |
| BR-AAS-004     | Bắt buộc đổi mật khẩu khi mustChangePassword=true      | ☐       |
| BR-AAS-005     | Chỉ 3 vai trò: ADMIN, ACCOUNTANT, RESIDENT_MANAGER     | ☐       |
| BR-AAS-006     | Audit log không ghi mật khẩu dạng plaintext            | ☐       |
| BR-AAS-007     | Chặn khóa/đổi role ADMIN ACTIVE cuối cùng              | ☐       |

---

## 8. Out-of-Scope Sprint 1 (Chưa test)

- UC-AAS-004: Tra cứu, lọc, xuất Excel Audit Log → **Sprint 2 (WBS 3.1.1)**
- Giao diện JavaFX Desktop → **WBS 2.3.2 (Mạnh)**
- Module HOM, HRM → **WBS 2.2, 2.3.1**
- Email/SMS/Zalo OTP, đăng ký công khai `/register` → **Ngoài phạm vi**

---

