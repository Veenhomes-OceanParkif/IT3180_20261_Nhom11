# Hướng Dẫn Tích Hợp Module AAS (Authentication & Authorization Subsystem)
## Dành cho các Module HOM, HRM, FIN, PRK, REP & Client JavaFX Desktop
**Dự án:** Hệ thống Quản lý Chung cư BlueMoon (IT3180 – Nhóm 11)  
**Tác giả:** Mai Hoàng Sơn (Senior Backend Engineer – Phụ trách AAS Sprint 1)  
**Phiên bản:** 1.0 (Hoàn thành kiểm thử 44/44 test cases – Milestone 1)

---

## 1. Tổng quan Kiến trúc

Hệ thống BlueMoon được thiết kế theo kiến trúc **Modular Monolith** trên nền tảng **Spring Boot 3.3.5 (Java 21)**.
* **Module AAS** phụ trách: Xác thực (JWT), phân quyền (RBAC 3 vai trò: `ADMIN`, `ACCOUNTANT`, `RESIDENT_MANAGER`), quản lý tài khoản nội bộ và ghi nhật ký kiểm toán bất biến (**Audit Log**).
* Các module nghiệp vụ khác (**HOM**, **HRM**, **FIN**, **PRK**, **REP**) khi phát triển sẽ gọi trực tiếp các Java Interface dùng chung trong package `com.bluemoon.common.*` mà **không cần gọi HTTP nội bộ** và **không kết nối CSDL chéo**.

```
com.bluemoon
├── common/                  <-- TẤT CẢ CÁC MODULE SỬ DỤNG CHUNG TẠI ĐÂY
│   ├── audit/               <-- Interface AuditLogger & Request DTO
│   ├── entity/              <-- Entity AuditLog (bất biến)
│   ├── exception/           <-- ApiResponse, BlueMoonException, GlobalExceptionHandler
│   ├── integration/         <-- EmployeeExistenceChecker (Hook cho HRM)
│   └── repository/          <-- AuditLogRepository (chỉ save)
├── aas/                     <-- MODULE XÁC THỰC & PHÂN QUYỀN (Sơn)
├── hom/                     <-- MODULE CĂN HỘ & CƯ DÂN (Sprint 1)
├── hrm/                     <-- MODULE NHÂN SỰ (Sprint 1)
├── fin/                     <-- MODULE TÀI CHÍNH KẾ TOÁN (Sprint 2)
├── prk/                     <-- MODULE GIỮ XE (Sprint 2)
└── rep/                     <-- MODULE BÁO CÁO (Sprint 2)
```

---

## 2. Hướng Dẫn Dành Cho Backend Modules (HOM, HRM, FIN, PRK, REP)

### 2.1. Ghi Nhật Ký Kiểm Toán (Audit Log)
Mọi thao tác thay đổi dữ liệu quan trọng (Thêm căn hộ, sửa nhân sự, thu phí, phân chỗ đỗ xe...) **bắt buộc phải ghi Audit Log** theo quy định SRS (BR-AAS-006, NFR-AUD-001).

#### Cách dùng trong Service của bạn:
Chỉ cần `@Autowired` interface `AuditLogger` và gọi phương thức `.log(...)`:

```java
package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApartmentService {

    // 1. Inject AuditLogger dùng chung
    private final AuditLogger auditLogger;

    @Transactional
    public void createUnit(UnitCreateRequest request, Long currentUserId, String currentUsername, String currentUserRole, String clientIp) {
        // ... Logic nghiệp vụ tạo căn hộ ...

        // 2. Ghi Audit Log
        auditLogger.log(AuditLogRequest.builder()
                .actorId(currentUserId)
                .actorUsername(currentUsername)
                .actorRole(currentUserRole)
                .actionType("UNIT_CREATED")              // Tên hành động
                .targetType(AuditTargetType.UNIT)        // Loại đối tượng (UNIT, RESIDENT, EMPLOYEE...)
                .targetId(String.valueOf(savedUnit.getId())) // ID của đối tượng bị tác động
                .details("Tạo mới căn hộ số " + savedUnit.getUnitCode() + " tầng " + savedUnit.getFloor())
                .clientIp(clientIp)
                .build());
    }
}
```

> **Đặc tính kỹ thuật an toàn của `AuditLogger`:**
> * Ghi log với transaction độc lập `Propagation.REQUIRES_NEW`. 
> * **Không bao giờ bị rollback** kể cả khi transaction nghiệp vụ của bạn ném lỗi hoặc thất bại.
> * Bảng `audit_logs` là **Append-only (Bất biến)**: Chỉ có lệnh `INSERT`, không hỗ trợ `UPDATE` hay `DELETE`.
> * Tuyệt đối **không ghi mật khẩu** hoặc token vào trường `details`.

#### Quy ước Target Type (`AuditTargetType`):
* `USER_ACCOUNT`: Tài khoản người dùng
* `UNIT`: Căn hộ (Module HOM)
* `HOUSEHOLD`: Hộ gia đình (Module HOM)
* `RESIDENT`: Cư dân (Module HOM)
* `EMPLOYEE`: Nhân viên (Module HRM)
* `FEE_INVOICE`: Hóa đơn thu phí (Module FIN)
* `PARKING_CARD`: Thẻ xe (Module PRK)

---

### 2.2. Hook Tích Hợp Kiểm Tra Nhân Sự (Module HRM)
Theo đặc tả **FR-HRM-003**, khi Admin tạo tài khoản có thể liên kết 1-1 với mã hồ sơ nhân viên (`employeeId`).

* **Trong Sprint 1:** AAS đã cung cấp sẵn bean `DefaultEmployeeExistenceChecker` (luôn trả về `true` để các module khác test trước mà không bị chặn).
* **Khi Module HRM triển khai (Sprint 2):** Chỉ cần tạo 1 bean `@Component("hrmEmployeeExistenceChecker")` để override:

```java
package com.bluemoon.hrm.integration;

import com.bluemoon.common.integration.EmployeeExistenceChecker;
import com.bluemoon.hrm.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("hrmEmployeeExistenceChecker")
@RequiredArgsConstructor
public class HrmEmployeeExistenceChecker implements EmployeeExistenceChecker {

    private final EmployeeRepository employeeRepository;

    @Override
    public boolean exists(Long employeeId) {
        return employeeRepository.existsById(employeeId);
    }
}
```

---

### 2.3. Lấy Thông Tin Người Dùng Đang Đăng Nhập & Phân Quyền Endpoint
Trong mọi Controller của các module khác:

#### Cách lấy thông tin Actor từ Token:
Sử dụng annotation `@AuthenticationPrincipal BlueMoonPrincipal principal`:

```java
package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/hom/units")
public class UnitController {

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')") // Phân quyền
    public ResponseEntity<ApiResponse<?>> getUnits(@AuthenticationPrincipal BlueMoonPrincipal principal) {
        Long userId = principal.getId();
        String username = principal.getUsername();
        String role = principal.getRole(); // "ADMIN" | "ACCOUNTANT" | "RESIDENT_MANAGER"
        
        // ... Thực hiện nghiệp vụ ...
    }
}
```

#### Ma trận quyền theo SRS:
* `@PreAuthorize("hasRole('ADMIN')")`: Chỉ Quản trị viên (AAS, quản lý hệ thống).
* `@PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")`: Dành cho Quản lý cư dân, căn hộ (HOM), nhân viên (HRM), giữ xe (PRK).
* `@PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")`: Dành cho Kế toán, tài chính (FIN), thu phí.

> **Lưu ý bảo mật:** Bộ lọc `MustChangePasswordFilter` của AAS sẽ tự động chặn mọi request nếu tài khoản chưa đổi mật khẩu lần đầu (`mustChangePassword = true`). Các module khác **hoàn toàn không cần viết lại logic kiểm tra này**.

---

### 2.4. Chuẩn Hóa Phản Hồi API & Báo Lỗi Tiếng Việt
Mọi API trong toàn bộ hệ thống phải trả về theo cấu trúc `ApiResponse<T>` thống nhất (NFR-USA-001):

#### Thành công:
```java
return ResponseEntity.ok(ApiResponse.success(data, "Cập nhật thành công"));
return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(data, "Tạo mới thành công"));
```

#### Báo lỗi nghiệp vụ (Ném `BlueMoonException`):
Không cần `try/catch` thủ công, ném thẳng exception, `GlobalExceptionHandler` sẽ tự động chuyển thành HTTP Status và thông báo tiếng Việt:

```java
throw BlueMoonException.badRequest("Mã căn hộ đã tồn tại trên tầng này"); // Trả HTTP 400
throw BlueMoonException.notFound("Không tìm thấy thông tin cư dân");         // Trả HTTP 404
throw BlueMoonException.conflict("Căn hộ đã có chủ hộ đăng ký");          // Trả HTTP 409
throw BlueMoonException.forbidden("Bạn không có quyền chỉnh sửa mục này");   // Trả HTTP 403
```

---

## 3. Hướng Dẫn Dành Cho Client (JavaFX Desktop / Web)

### 3.1. Cơ Chế Xác Thực (Stateless JWT)
Mọi request (trừ `POST /api/v1/auth/login`) đều phải gửi kèm Header:
```http
Authorization: Bearer <accessToken>
```

### 3.2. Bảng Tổng Hợp API Endpoints Module AAS

| Phương thức | Đường dẫn API | Quyền hạn | Mục đích sử dụng |
|-------------|---------------|-----------|-------------------|
| **POST** | `/api/v1/auth/login` | Public | Đăng nhập hệ thống, nhận JWT |
| **POST** | `/api/v1/auth/logout` | Đã đăng nhập | Đăng xuất, ghi Audit LOGOUT |
| **GET** | `/api/v1/me` | Đã đăng nhập | Xem thông tin hồ sơ của bản thân |
| **PUT** | `/api/v1/me` | Đã đăng nhập | Cập nhật Họ tên, SĐT (10 số), Email |
| **POST** | `/api/v1/me/change-password` | Đã đăng nhập | Đổi mật khẩu (trả về token mới) |
| **GET** | `/api/v1/admin/accounts` | `ADMIN` | Danh sách tài khoản (phân trang, lọc) |
| **GET** | `/api/v1/admin/accounts/{id}` | `ADMIN` | Chi tiết tài khoản |
| **POST** | `/api/v1/admin/accounts` | `ADMIN` | Tạo tài khoản mới cho nhân sự |
| **PUT** | `/api/v1/admin/accounts/{id}` | `ADMIN` | Cập nhật thông tin/đổi vai trò tài khoản |
| **PATCH** | `/api/v1/admin/accounts/{id}/status` | `ADMIN` | Khóa (`DISABLED`) hoặc Mở lại (`ACTIVE`) |
| **POST** | `/api/v1/admin/accounts/{id}/unlock` | `ADMIN` | Mở khóa tài khoản bị khóa 15p (`LOCKED`) |
| **POST** | `/api/v1/admin/accounts/{id}/reset-password` | `ADMIN` | Cấp lại mật khẩu tạm thời |

---

### 3.3. Chi Tiết Payload & Định Dạng Request / Response

#### 1. Đăng nhập (`POST /api/v1/auth/login`)
* **Request:**
  ```json
  {
    "username": "admin",
    "password": "Admin@12345"
  }
  ```
* **Response 200 (Thành công):**
  ```json
  {
    "success": true,
    "message": "Đăng nhập thành công",
    "data": {
      "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
      "tokenType": "Bearer",
      "expiresIn": 86400,
      "user": {
        "id": 1,
        "username": "admin",
        "fullName": "Quản trị viên hệ thống",
        "role": "ADMIN",
        "status": "ACTIVE",
        "mustChangePassword": true,
        "lastLoginAt": "2026-11-28 14:00:00"
      }
    }
  }
  ```
* **Response 401 (Sai thông tin):**
  ```json
  {
    "success": false,
    "message": "Tên đăng nhập hoặc mật khẩu không đúng"
  }
  ```
* **Response 423 (Bị khóa tạm thời do sai 5 lần):**
  ```json
  {
    "success": false,
    "message": "Sai mật khẩu 5 lần liên tiếp. Tài khoản bị khóa tạm thời 15 phút. Vui lòng liên hệ quản trị viên để mở khóa sớm hơn."
  }
  ```

---

#### 2. Đổi mật khẩu (`POST /api/v1/me/change-password`)
* **Request:**
  ```json
  {
    "currentPassword": "Admin@12345",
    "newPassword": "Admin@NewPass!1",
    "confirmNewPassword": "Admin@NewPass!1"
  }
  ```
* **Response 200 (Thành công – Cấp JWT mới):**
  ```json
  {
    "success": true,
    "message": "Đổi mật khẩu thành công. Token mới đã được cấp.",
    "data": {
      "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
      "tokenType": "Bearer",
      "expiresIn": 86400,
      "user": {
        "id": 1,
        "username": "admin",
        "mustChangePassword": false
      }
    }
  }
  ```

---

#### 3. Tạo tài khoản (`POST /api/v1/admin/accounts`) – Chỉ `ADMIN`
* **Request:**
  ```json
  {
    "username": "ketoan01",
    "fullName": "Nguyễn Văn Kế Toán",
    "role": "ACCOUNTANT",
    "temporaryPassword": "Temp@12345",
    "phone": "0901234567",
    "email": "ketoan@bluemoon.vn",
    "employeeId": 12
  }
  ```
* **Response 201 (Created):**
  ```json
  {
    "success": true,
    "message": "Tạo tài khoản thành công",
    "data": {
      "id": 2,
      "username": "ketoan01",
      "fullName": "Nguyễn Văn Kế Toán",
      "role": "ACCOUNTANT",
      "status": "ACTIVE",
      "mustChangePassword": true,
      "employeeId": 12
    }
  }
  ```

---

## 4. Hướng Dẫn Chạy Cục Bộ & Tự Kiểm Thử

1. **Khởi động Server (Chế độ In-memory H2, không cần cài MySQL):**
   * Nhấp đúp chuột file: `run-backend.bat`
   * Server sẽ chạy tại cổng `8080`.
2. **Kiểm thử trực quan trên Web Portal:**
   * Mở file: `test-portal.html` (hoặc truy cập trình duyệt: `http://localhost:8080`).
   * Bấm các nút kịch bản 1-Click để kiểm tra tự động tất cả các luồng.
3. **Chạy lại toàn bộ 44 Automated Unit & Integration Tests:**
   ```powershell
   $env:JAVA_HOME = "D:\Tools\jdk21"
   $env:Path = "D:\Tools\jdk21\bin;D:\Tools\apache-maven\bin;" + $env:Path
   cd "D:\Code\New folder\IT3180_20261_Nhom11\backend"
   mvn clean test
   ```
   *Kết quả kiểm thử bảo đảm: 44 tests run, 0 failures, 0 errors, 100% PASS.*

---
*Mọi thắc mắc hoặc yêu cầu bổ sung hook kết nối, vui lòng liên hệ Mai Hoàng Sơn (AAS Subsystem Lead).*
