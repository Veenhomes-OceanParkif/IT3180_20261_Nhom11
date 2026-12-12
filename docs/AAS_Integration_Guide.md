# Hướng dẫn Tích hợp Xác thực, Phân quyền & Thành phần Dùng chung

**Hệ thống Quản lý Chung cư BlueMoon (IT3180 – Nhóm 11)**

Tài liệu quy định chuẩn kết nối giữa phân hệ Xác thực & Phân quyền (`AAS`), gói thành phần dùng chung (`com.bluemoon.common`), các phân hệ nghiệp vụ (`HOM`, `HRM`, `FIN`, `PRK`, `REP`) và ứng dụng Desktop JavaFX.

---

## 1. Nguyên tắc kiến trúc Modular Monolith

Ứng dụng chạy trong một tiến trình Spring Boot 3.3.5 (Java 21), chia ranh giới theo package:

```text
com.bluemoon
├── common/
│   ├── audit/         # AuditLogger, AuditLogRequest, AuditActionType, AuditTargetType
│   ├── crypto/        # NationalIdCrypto (AES-GCM + HMAC-SHA256 + mask)
│   ├── entity/        # AuditLog (bảng audit_logs chỉ ghi thêm)
│   ├── exception/     # ApiResponse, BlueMoonException, GlobalExceptionHandler
│   ├── integration/   # Hook kiểm tra ràng buộc và Query Provider liên phân hệ (HRM, HOM, FIN, PRK, REP)
│   ├── repository/    # AuditLogRepository
│   └── service/       # AuditLogService
├── aas/               # Xác thực JWT, phân quyền RBAC, quản lý tài khoản nội bộ
├── hom/               # Căn hộ, chủ sở hữu, hộ gia đình, nhân khẩu, tạm trú/tạm vắng
├── hrm/               # Hồ sơ nhân sự, danh mục bộ phận và chức danh
├── fin/               # Thu phí, thanh toán và công nợ
├── prk/               # Phương tiện, đăng ký xe và thẻ xe
└── rep/               # Tra cứu liên phân hệ và báo cáo thống kê
```

Quy tắc phụ thuộc giữa các phân hệ:

1. Một phân hệ không truy cập trực tiếp `Entity` hoặc `Repository` của phân hệ khác.
2. Mọi trao đổi dữ liệu liên phân hệ đi qua các interface đặt tại `com.bluemoon.common.integration` hoặc interface công khai của phân hệ đích (không gọi vòng qua HTTP nội bộ).

---

## 2. Các thành phần dùng chung cho Backend

### 2.1. Ghi nhật ký thao tác (`AuditLogger`)

Theo `BR-AAS-006` và `NFR-AUD-001`, các thao tác tạo, cập nhật, khóa/ngừng sử dụng, xuất dữ liệu hoặc từ chối quyền truy cập đều phải ghi vào bảng `audit_logs`.

Tiêm `AuditLogger` vào tầng `Service` và gọi `log(...)`:

```java
auditLogger.log(AuditLogRequest.builder()
        .actorId(actorId)
        .actorUsername(actorUsername)
        .actorRole(actorRole)
        .actionType(AuditActionType.UNIT_CREATED)
        .targetType(AuditTargetType.UNIT)
        .targetId(String.valueOf(savedUnit.getId()))
        .details("Tạo căn hộ " + savedUnit.getUnitCode())
        .clientIp(clientIp)
        .build());
```

Đặc điểm vận hành của `AuditLogService`:

- Chạy với `Propagation.REQUIRES_NEW`, giữ lại bản ghi kiểm toán ngay cả khi giao dịch nghiệp vụ bên ngoài bị rollback (ví dụ đăng nhập sai hoặc truy cập trái phép).
- Bảng `audit_logs` chỉ cho phép thêm bản ghi mới (`INSERT`), không cung cấp hàm sửa hay xóa.
- Không đưa mật khẩu thô, mã băm mật khẩu, JWT hay CCCD đầy đủ vào trường `details`.

### 2.2. Mã hóa và tra cứu số CCCD/CMND (`NationalIdCrypto`)

Theo `NFR-SEC-004` và `BR-HOM-007`, số CCCD (12 chữ số) hoặc CMND (9 chữ số) không lưu dạng văn bản thuần trong cơ sở dữ liệu. Các bảng `residents`, `unit_parties` và `employees` lưu ba cột:

- `national_id_enc`: Bản mã AES-GCM (kèm IV ngẫu nhiên) để giải mã khi vai trò được phép xem.
- `national_id_hash`: Giá trị băm HMAC-SHA256 cố định để kiểm tra trùng lặp và tra cứu khớp chính xác.
- `national_id_last4`: 4 chữ số cuối phục vụ hiển thị dạng che `****1234` qua `NationalIdCrypto.mask(last4)`.

Cách gọi trong `Service`:

```java
String normalized = nationalIdCrypto.normalize(rawNationalId);
NationalIdCrypto.Protected p = nationalIdCrypto.protect(normalized);
entity.setNationalIdEnc(p.cipher());
entity.setNationalIdHash(p.hash());
entity.setNationalIdLast4(p.last4());
```

### 2.3. Các hook tích hợp liên phân hệ

| Interface | Phân hệ gọi | Bean triển khai | Mục đích |
| :--- | :--- | :--- | :--- |
| `EmployeeExistenceChecker` | `AAS` | `HrmEmployeeExistenceChecker` (`HRM`) | Kiểm tra mã hồ sơ nhân sự tồn tại trước khi gắn với tài khoản (`FR-HRM-003`). |
| `EmployeeAccountLinkChecker` | `HRM` | `AasEmployeeAccountLinkChecker` (`AAS`) | Chặn xóa mềm hồ sơ nhân sự đang liên kết với tài khoản đăng nhập (`BR-HRM-002`). |
| `FinanceDebtCheckProvider` | `HOM` | `DefaultFinanceDebtCheckProvider` (sẽ thay bằng bean của `FIN` ở Sprint 2) | Kiểm tra căn hộ đã phát sinh `Charge` trước khi ngừng sử dụng (`UC-HOM-001`) và kiểm tra công nợ hộ khi kết thúc cư trú (`BR-FIN-007`). |
| `HouseholdQueryService` | `FIN`, `PRK`, `REP` | `HouseholdQueryServiceImpl` (`HOM`) | Truy vấn thông tin căn hộ và hộ gia đình đang hoạt động mà không đọc trực tiếp bảng của `HOM`. |
| `ResidencySummaryQueryProvider` | `REP` | `HomResidencySummaryQueryProvider` (`HOM`) | Cung cấp thông tin tổng hợp cư trú theo mã căn hộ hoặc CCCD cho `UC-REP-002`. |
| `FinanceSummaryQueryProvider` | `REP` | `DefaultFinanceSummaryQueryProvider` (thay bằng bean của `FIN` khi có `HouseholdCharge`) | Cung cấp tổng quan phải thu, đã thu và công nợ của hộ cho `UC-REP-002`. |
| `ParkingSummaryQueryProvider` | `REP` | `DefaultParkingSummaryQueryProvider` (thay bằng bean của `PRK` khi hợp nhất) | Cung cấp danh sách biển số và thẻ xe đang hoạt động của căn hộ cho `UC-REP-002`. |
| `ResidentReportQueryProvider` | `REP` | `HomResidentReportQueryProvider` (`HOM`) | Cung cấp dữ liệu tổng hợp hộ, nhân khẩu, loại cư trú và biến động theo kỳ tháng cho `UC-REP-003` và `UC-REP-004`. |

### 2.4. Trích xuất người dùng hiện hành và phân quyền `@PreAuthorize`

Các controller nhận thông tin người gọi từ JWT thông qua `@AuthenticationPrincipal BlueMoonPrincipal principal`:

```java
@PostMapping
@PreAuthorize("hasRole('RESIDENT_MANAGER')")
public ResponseEntity<ApiResponse<UnitResponse>> createUnit(
        @Valid @RequestBody UnitCreateRequest request,
        @AuthenticationPrincipal BlueMoonPrincipal principal,
        HttpServletRequest httpRequest) {
    // principal.getId(), principal.getUsername(), principal.getRole()
}
```

Quy ước phân quyền theo SRS (`BR-PRM-001`):

- Quản trị tài khoản (`/api/v1/admin/**`) và quản lý nhân sự (`/api/v1/hrm/**`): `@PreAuthorize("hasRole('ADMIN')")`.
- Các API thay đổi dữ liệu cư trú và cảnh báo tạm trú/tạm vắng (`HOM`): `@PreAuthorize("hasRole('RESIDENT_MANAGER')")`.
- Các API tra cứu căn hộ, hộ gia đình, nhân khẩu, xuất danh sách căn hộ (`UC-HOM-007`) và tra cứu tổng hợp liên phân hệ `/api/v1/rep/unified-search` (`UC-REP-002`): `@PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")`, kết hợp lọc phạm vi khối dữ liệu và che CCCD theo vai trò ở tầng `Service`.
- `MustChangePasswordFilter` tự động chặn với mã `403` mọi yêu cầu ngoài `/api/v1/me`, `/api/v1/me/change-password` và `/api/v1/auth/logout` khi `mustChangePassword = true`.
- `CustomAccessDeniedHandler` tự động ghi nhận `ACCESS_DENIED` vào Audit Log mỗi khi trả mã `403`.

### 2.5. Khuôn phản hồi `ApiResponse<T>` và xử lý ngoại lệ

Mọi API JSON trả về cấu trúc thống nhất:

```json
{
  "success": true,
  "message": "Thao tác thành công",
  "data": {},
  "timestamp": "2026-12-05T18:30:00"
}
```

Khi vi phạm quy tắc nghiệp vụ, ném trực tiếp `BlueMoonException` để `GlobalExceptionHandler` chuyển thành mã HTTP tương ứng:

- `BlueMoonException.badRequest("...")` -> `400 Bad Request`
- `BlueMoonException.unauthorized("...")` -> `401 Unauthorized`
- `BlueMoonException.forbidden("...")` -> `403 Forbidden`
- `BlueMoonException.notFound("...")` -> `404 Not Found`
- `BlueMoonException.conflict("...")` -> `409 Conflict`

---

## 3. Đặc tả giao tiếp Client – AAS REST API

Trừ `POST /api/v1/auth/login`, mọi yêu cầu từ Desktop Client phải đính kèm header:

```http
Authorization: Bearer <accessToken>
```

### 3.1. Đăng nhập (`POST /api/v1/auth/login`)

Yêu cầu:

```json
{
  "username": "admin",
  "password": "Admin@12345"
}
```

Phản hồi `200 OK`:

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
      "lastLoginAt": "2026-12-05 09:00:00"
    }
  }
}
```

Các mã lỗi đăng nhập cần xử lý trên Client:

- `401 Unauthorized`: Tên đăng nhập không tồn tại hoặc sai mật khẩu (thông báo chung, không phân biệt nguyên nhân).
- `423 Locked`: Nhập sai mật khẩu 5 lần liên tiếp hoặc tài khoản vẫn đang trong thời gian khóa tạm 15 phút (`BR-AAS-003`).
- `403 Forbidden`: Tài khoản đã bị vô hiệu hóa (`DISABLED`).

### 3.2. Đổi mật khẩu (`POST /api/v1/me/change-password`)

Yêu cầu mật khẩu mới tối thiểu 8 ký tự, khác mật khẩu hiện tại và khớp trường xác nhận:

```json
{
  "currentPassword": "Admin@12345",
  "newPassword": "Admin@NewPass1",
  "confirmNewPassword": "Admin@NewPass1"
}
```

Sau khi đổi thành công, API trả về đối tượng `LoginResponse` chứa `accessToken` mới với cờ `mustChangePassword = false`. Client cần cập nhật ngay token mới vào phiên làm việc.

### 3.3. Cấp tài khoản nội bộ (`POST /api/v1/admin/accounts` – `ADMIN`)

```json
{
  "username": "quanly01",
  "fullName": "Trần Thị Quản Lý",
  "role": "RESIDENT_MANAGER",
  "temporaryPassword": "Temp@12345",
  "phone": "0901234567",
  "email": "quanly01@bluemoon.vn",
  "employeeId": 1
}
```

Tài khoản mới tạo luôn có `status = ACTIVE` và `mustChangePassword = true`. Nếu truyền `employeeId`, hệ thống kiểm tra hồ sơ nhân sự tồn tại trong `HRM` và chưa gắn với bất kỳ tài khoản nào khác.

### 3.4. Tra cứu và xuất Nhật ký thao tác (`UC-AAS-004` – `ADMIN`)

- `GET /api/v1/admin/audit-logs?fromDate=&toDate=&actorUsername=&actionType=&targetType=&keyword=&page=0&size=20`: Truy vấn phân trang nhật ký thao tác theo thứ tự mới nhất trước (`fromDate <= toDate`).
- `GET /api/v1/admin/audit-logs/{id}`: Xem chi tiết một bản ghi kiểm toán.
- `GET /api/v1/admin/audit-logs/export`: Xuất danh sách kết quả lọc ra tệp `.xlsx` và tự động ghi nhận sự kiện `AUDIT_LOG_EXPORTED`.
