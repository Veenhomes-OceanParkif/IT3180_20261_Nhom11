# BlueMoon Backend – Sprint 1 (WBS 2.1.1 + 2.1.2 + 2.3.3)

## Hệ thống Quản lý Chung cư BlueMoon – IT3180 Nhóm 11
**Người phụ trách:** Mai Hoàng Sơn | **Sprint 1** | **Module AAS**

---

## Cấu trúc dự án

```
backend/
├── src/main/java/com/bluemoon/
│   ├── BlueMoonApplication.java           # Entry point
│   ├── common/
│   │   ├── audit/
│   │   │   ├── AuditLogger.java           # Interface công khai (AAS/HOM/HRM/FIN/PRK/REP)
│   │   │   ├── AuditLogRequest.java       # Request object ghi log
│   │   │   ├── AuditActionType.java       # Danh mục action_type chuẩn
│   │   │   └── AuditTargetType.java       # Danh mục target_type chuẩn
│   │   ├── entity/AuditLog.java           # Entity bất biến (audit_logs)
│   │   ├── exception/
│   │   │   ├── ApiResponse.java           # Chuẩn phản hồi API
│   │   │   ├── BlueMoonException.java     # Exception nghiệp vụ
│   │   │   └── GlobalExceptionHandler.java
│   │   ├── integration/
│   │   │   ├── EmployeeExistenceChecker.java  # Hook cho HRM
│   │   │   └── DefaultEmployeeExistenceChecker.java
│   │   ├── repository/AuditLogRepository.java # Chỉ ghi, không có delete
│   │   └── service/AuditLogService.java   # Implements AuditLogger (REQUIRES_NEW)
│   └── aas/
│       ├── bootstrap/AdminBootstrapRunner.java  # Khởi tạo ADMIN mặc định
│       ├── controller/
│       │   ├── AuthController.java        # POST /auth/login, /auth/logout
│       │   ├── ProfileController.java     # GET/PUT /me, POST /me/change-password
│       │   └── AccountController.java     # /admin/accounts/** (ADMIN only)
│       ├── dto/                           # LoginRequest, LoginResponse, ChangePasswordRequest...
│       ├── entity/
│       │   ├── UserAccount.java           # Entity (user_accounts)
│       │   ├── UserRole.java              # ADMIN, ACCOUNTANT, RESIDENT_MANAGER
│       │   └── UserStatus.java            # ACTIVE, LOCKED, DISABLED
│       ├── repository/UserAccountRepository.java
│       ├── security/
│       │   ├── JwtTokenProvider.java      # Phát hành & xác thực JWT (HS512)
│       │   ├── JwtAuthenticationFilter.java
│       │   ├── MustChangePasswordFilter.java  # BR-AAS-004
│       │   ├── BlueMoonPrincipal.java
│       │   ├── SecurityConfig.java        # RBAC 3 roles, stateless
│       │   ├── CustomAccessDeniedHandler.java  # 403 + Audit ACCESS_DENIED
│       │   └── CustomAuthenticationEntryPoint.java  # 401 tiếng Việt
│       └── service/
│           ├── AuthService.java           # UC-AAS-001 (login, logout)
│           ├── ProfileService.java        # UC-AAS-002 (profile, change-password)
│           └── AccountManagementService.java  # UC-AAS-003 (CRUD accounts)
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/V1__init_aas_schema.sql
└── src/test/
    ├── resources/
    │   ├── application.yml               # Test config (H2 in-memory)
    │   └── db/migration/V1__init_aas_schema.sql  # H2-compatible
    └── java/com/bluemoon/
        ├── aas/
        │   ├── controller/AasIntegrationTest.java  # 17 integration test cases
        │   └── service/
        │       ├── AuthServiceTest.java   # 7 unit tests (AC01..AC05)
        │       ├── ProfileServiceTest.java # 6 unit tests (AC04)
        │       └── AccountManagementServiceTest.java # 9 unit tests (AC01..AC04)
        └── common/service/AuditLogServiceTest.java  # 4 unit tests (AC04)
```

---

## API Endpoints

### Authentication – UC-AAS-001

| Method | Endpoint               | Auth      | Mô tả                |
|--------|------------------------|-----------|----------------------|
| POST   | `/api/v1/auth/login`   | Public    | Đăng nhập, nhận JWT  |
| POST   | `/api/v1/auth/logout`  | Bearer    | Đăng xuất            |

### Profile – UC-AAS-002

| Method | Endpoint                       | Auth      | Mô tả                     |
|--------|--------------------------------|-----------|---------------------------|
| GET    | `/api/v1/me`                   | Bearer    | Xem thông tin cá nhân     |
| PUT    | `/api/v1/me`                   | Bearer    | Cập nhật thông tin cá nhân|
| POST   | `/api/v1/me/change-password`   | Bearer    | Đổi mật khẩu (→ JWT mới) |

### Account Management – UC-AAS-003 (ADMIN only)

| Method | Endpoint                                   | Auth         | Mô tả                      |
|--------|--------------------------------------------|--------------|----------------------------|
| GET    | `/api/v1/admin/accounts`                   | Bearer ADMIN | Danh sách (phân trang, lọc)|
| GET    | `/api/v1/admin/accounts/{id}`              | Bearer ADMIN | Chi tiết tài khoản          |
| POST   | `/api/v1/admin/accounts`                   | Bearer ADMIN | Tạo tài khoản mới           |
| PUT    | `/api/v1/admin/accounts/{id}`              | Bearer ADMIN | Cập nhật thông tin          |
| PATCH  | `/api/v1/admin/accounts/{id}/status`       | Bearer ADMIN | Khóa / kích hoạt            |
| POST   | `/api/v1/admin/accounts/{id}/unlock`       | Bearer ADMIN | Mở khóa LOCKED              |
| POST   | `/api/v1/admin/accounts/{id}/reset-password` | Bearer ADMIN | Reset mật khẩu tạm         |

---

## Hướng dẫn chạy cục bộ

### Yêu cầu
- Java 21+
- Maven 3.9+
- MySQL 8.0

### 1. Tạo database MySQL

```sql
CREATE DATABASE bluemoon_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'bluemoon_user'@'localhost' IDENTIFIED BY 'bluemoon_pass';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon_user'@'localhost';
FLUSH PRIVILEGES;
```

### 2. Cấu hình (tùy chọn – dùng biến môi trường)

```bash
export DB_HOST=localhost
export DB_PORT=3306
export DB_NAME=bluemoon_db
export DB_USERNAME=bluemoon_user
export DB_PASSWORD=bluemoon_pass
export JWT_SECRET=BlueMoon_JWT_Secret_Key_32_Characters_Min_For_HS512_Algorithm_2024!
export BOOTSTRAP_ADMIN_PASSWORD=Admin@12345
```

### 3. Build & Run

```bash
cd backend
mvn clean package -DskipTests
java -jar target/bluemoon-backend-1.0.0-SNAPSHOT.jar
```

### 4. Chạy test

```bash
cd backend
mvn test
```

### 5. Test API nhanh

```bash
# Đăng nhập
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin@12345"}' | python3 -m json.tool

# Dùng token để xem /me
TOKEN="<access_token_from_above>"
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/me | python3 -m json.tool
```

---

## Tài khoản ADMIN mặc định (BR-AAS-001)

| Field    | Giá trị mặc định       |
|----------|------------------------|
| Username | `admin`                |
| Password | `Admin@12345`          |
| Role     | ADMIN                  |
| Status   | ACTIVE                 |
| must_change_password | TRUE (phải đổi ngay) |

> ⚠️ **Bắt buộc đổi mật khẩu ngay sau lần đăng nhập đầu tiên!**

---

## Phạm vi Sprint 1 – Out of Scope

- ❌ UC-AAS-004 (Audit Log search/export Excel) → Sprint 2 WBS 3.1.1
- ❌ Giao diện JavaFX Desktop → WBS 2.3.2 (Mạnh)
- ❌ Module HOM, HRM → WBS 2.2, 2.3.1
- ❌ Endpoint `/register` công khai → Không bao giờ
- ❌ Email/SMS/Zalo OTP → Ngoài phạm vi

---

*Sprint 1 | IT3180 – Nhóm 11 | Mai Hoàng Sơn*
