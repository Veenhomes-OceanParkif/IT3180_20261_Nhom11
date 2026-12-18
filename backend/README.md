# BlueMoon Backend

Ứng dụng Backend của Hệ thống Quản lý Chung cư BlueMoon, xây dựng trên **Java 21** và **Spring Boot 3.3.5** theo kiến trúc **Modular Monolith**. Các phân hệ nghiệp vụ dùng chung một tiến trình thực thi, phân tách ranh giới dữ liệu theo package và giao tiếp chéo qua các Java interface trong `com.bluemoon.common`.

---

## Cấu trúc mã nguồn

```text
backend/
├── pom.xml
├── Dockerfile
└── src/
    ├── main/
    │   ├── java/com/bluemoon/
    │   │   ├── BlueMoonApplication.java
    │   │   ├── common/                 # Thành phần nền tảng dùng chung toàn hệ thống
    │   │   │   ├── audit/              # AuditLogger, AuditLogRequest, hằng số action/target
    │   │   │   ├── crypto/             # NationalIdCrypto (mã hóa AES-GCM + băm HMAC-SHA256)
    │   │   │   ├── entity/             # AuditLog (bảng audit_logs chỉ ghi thêm)
    │   │   │   ├── exception/          # ApiResponse, BlueMoonException, GlobalExceptionHandler
    │   │   │   ├── integration/        # Hook và Query Provider liên phân hệ (HRM, HOM, FIN, PRK, REP)
    │   │   │   ├── repository/         # AuditLogRepository
    │   │   │   └── service/            # AuditLogService (Propagation.REQUIRES_NEW)
    │   │   ├── aas/                    # Xác thực JWT, phân quyền RBAC, tài khoản nội bộ
    │   │   ├── hom/                    # Căn hộ, chủ sở hữu, hộ gia đình, nhân khẩu, tạm trú/tạm vắng
    │   │   ├── hrm/                    # Hồ sơ nhân sự, bộ phận, chức danh
    │   │   ├── fin/                    # Khoản thu, chính sách giá, kỳ thu, công nợ, thanh toán & bảng kê (UC-FIN-001..008)
    │   │   ├── prk/                    # Đăng ký phương tiện, thẻ gửi xe & tính phí xe liên phân hệ (UC-PRK-001..004)
    │   │   └── rep/                    # Thống kê thu phí, tra cứu tổng hợp & báo cáo nhân khẩu (UC-REP-001..004)
    │   └── resources/
    │       ├── application.yml
    │       ├── static/index.html       # Trang kiểm thử API nội bộ
    │       ├── db/demo/demo-seed.sql   # Kịch bản nạp dữ liệu mẫu tự động khi chạy thử/đào tạo
    │       └── db/migration/           # Kịch bản Flyway V1-V10 (AAS, HOM, HRM, FIN, PRK, REP)
    └── test/java/com/bluemoon/         # Bộ kiểm thử đơn vị và kiểm thử tích hợp toàn hệ thống (304+ test)
```

---

## Danh mục API đã triển khai

### 1. Xác thực & Hồ sơ cá nhân (`UC-AAS-001`, `UC-AAS-002`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/login` | Công khai | Xác thực tài khoản, khóa tạm 15 phút nếu sai 5 lần liên tiếp |
| `POST` | `/api/v1/auth/logout` | Đã xác thực | Đăng xuất và ghi nhận sự kiện `LOGOUT` vào Audit Log |
| `GET` | `/api/v1/me` | Đã xác thực | Xem hồ sơ tài khoản hiện hành |
| `PUT` | `/api/v1/me` | Đã xác thực | Cập nhật họ tên, số điện thoại (10 chữ số hoặc rỗng để xóa), email |
| `POST` | `/api/v1/me/change-password` | Đã xác thực | Đổi mật khẩu và nhận lại JWT mới (`mustChangePassword = false`) |

### 2. Quản trị tài khoản & Nhật ký thao tác (`UC-AAS-003`, `UC-AAS-004`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/admin/accounts` | `ADMIN` | Tra cứu, lọc và phân trang danh sách tài khoản |
| `GET` | `/api/v1/admin/accounts/{id}` | `ADMIN` | Xem chi tiết tài khoản |
| `POST` | `/api/v1/admin/accounts` | `ADMIN` | Cấp tài khoản nội bộ, liên kết tùy chọn với hồ sơ nhân sự |
| `PUT` | `/api/v1/admin/accounts/{id}` | `ADMIN` | Cập nhật thông tin hoặc vai trò (bảo vệ `ADMIN` hoạt động cuối cùng) |
| `PATCH` | `/api/v1/admin/accounts/{id}/status` | `ADMIN` | Vô hiệu hóa (`DISABLED`) hoặc kích hoạt lại (`ACTIVE`) |
| `POST` | `/api/v1/admin/accounts/{id}/unlock` | `ADMIN` | Mở khóa sớm cho tài khoản đang ở trạng thái `LOCKED` |
| `POST` | `/api/v1/admin/accounts/{id}/reset-password` | `ADMIN` | Đặt lại mật khẩu tạm và buộc đổi ở lần đăng nhập kế tiếp |
| `GET` | `/api/v1/admin/audit-logs` | `ADMIN` | Tra cứu, lọc phân trang nhật ký thao tác theo ngày, tài khoản, hành vi |
| `GET` | `/api/v1/admin/audit-logs/{id}` | `ADMIN` | Xem chi tiết một bản ghi nhật ký thao tác |
| `GET` | `/api/v1/admin/audit-logs/export` | `ADMIN` | Xuất kết quả lọc nhật ký thao tác ra tệp Excel (`.xlsx`) |

### 3. Căn hộ, Hộ gia đình & Nhân khẩu (`UC-HOM-001` .. `UC-HOM-009`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/hom/units` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Tra cứu, lọc căn hộ theo tầng, loại, diện tích, tình trạng cư trú |
| `GET` | `/api/v1/hom/units/export` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Xuất danh sách căn hộ ra tệp Excel (`.xlsx`) |
| `GET` | `/api/v1/hom/units/{id}` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Xem chi tiết căn hộ kèm chủ sở hữu/đại diện thuê hiệu lực |
| `POST` | `/api/v1/hom/units` | `RESIDENT_MANAGER` | Thêm căn hộ (`APARTMENT`, `PENTHOUSE`, `KIOSK`) |
| `PUT` | `/api/v1/hom/units/{id}` | `RESIDENT_MANAGER` | Cập nhật tầng, loại, diện tích căn hộ |
| `PATCH` | `/api/v1/hom/units/{id}/deactivate` | `RESIDENT_MANAGER` | Ngừng sử dụng căn hộ chưa phát sinh hộ gia đình hoặc khoản thu |
| `GET` | `/api/v1/hom/units/{unitId}/parties` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Danh sách chủ sở hữu (`OWNER`) và đại diện thuê (`TENANT_REPRESENTATIVE`) |
| `POST` | `/api/v1/hom/units/{unitId}/parties` | `RESIDENT_MANAGER` | Ghi nhận chủ sở hữu hoặc người đại diện thuê mới |
| `PUT` | `/api/v1/hom/unit-parties/{partyId}` | `RESIDENT_MANAGER` | Cập nhật bản ghi chủ sở hữu/đại diện thuê |
| `PATCH` | `/api/v1/hom/unit-parties/{partyId}/end` | `RESIDENT_MANAGER` | Kết thúc hiệu lực bản ghi chủ sở hữu/đại diện thuê |
| `GET` | `/api/v1/hom/households` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Tra cứu danh sách hộ gia đình |
| `GET` | `/api/v1/hom/households/{id}` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Chi tiết hộ gia đình, danh sách thành viên và lịch sử chủ hộ |
| `POST` | `/api/v1/hom/households` | `RESIDENT_MANAGER` | Tạo hộ gia đình kèm chủ hộ ban đầu trong một giao dịch |
| `PUT` | `/api/v1/hom/households/{id}` | `RESIDENT_MANAGER` | Cập nhật mã hộ, ngày bắt đầu cư trú |
| `POST` | `/api/v1/hom/households/{id}/change-head` | `RESIDENT_MANAGER` | Chuyển giao vai trò chủ hộ và lưu lịch sử |
| `POST` | `/api/v1/hom/households/{id}/end` | `RESIDENT_MANAGER` | Kết thúc cư trú khi hộ không còn thành viên `ACTIVE` |
| `GET` | `/api/v1/hom/residents` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Tra cứu nhân khẩu theo tên, CCCD khớp chính xác, căn hộ, tầng, loại cư trú |
| `GET` | `/api/v1/hom/residents/{id}` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Xem chi tiết nhân khẩu (`ACCOUNTANT` chỉ thấy 4 số cuối CCCD) |
| `POST` | `/api/v1/hom/households/{householdId}/residents` | `RESIDENT_MANAGER` | Thêm nhân khẩu vào hộ (hỗ trợ kèm khai báo tạm trú/tạm vắng) |
| `PUT` | `/api/v1/hom/residents/{id}` | `RESIDENT_MANAGER` | Cập nhật thông tin nhân khẩu đang hoạt động |
| `POST` | `/api/v1/hom/residents/{id}/lifecycle` | `RESIDENT_MANAGER` | Ghi nhận chuyển đi (`MOVED_OUT`) hoặc qua đời (`DECEASED`) |
| `POST` | `/api/v1/hom/residents/{id}/transfer` | `RESIDENT_MANAGER` | Chuyển nhân khẩu sang hộ gia đình khác |
| `GET` | `/api/v1/hom/memberships/{membershipId}/temporary-records` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Xem lịch sử tạm trú và tạm vắng của thành viên |
| `POST` | `/api/v1/hom/memberships/{membershipId}/temporary-residences` | `RESIDENT_MANAGER` | Ghi nhận tạm trú (tối thiểu 30 ngày) |
| `PUT` | `/api/v1/hom/temporary-residences/{id}` | `RESIDENT_MANAGER` | Gia hạn hoặc kết thúc sớm tạm trú |
| `POST` | `/api/v1/hom/memberships/{membershipId}/temporary-absences` | `RESIDENT_MANAGER` | Ghi nhận tạm vắng (trên 3 tháng, bắt buộc có lý do) |
| `PUT` | `/api/v1/hom/temporary-absences/{id}` | `RESIDENT_MANAGER` | Gia hạn hoặc ghi nhận ngày về thực tế của đợt tạm vắng |
| `GET` | `/api/v1/hom/temporary-records/alerts` | `RESIDENT_MANAGER` | Danh sách tạm trú/tạm vắng sắp hết hạn hoặc đã quá hạn |
| `PUT` | `/api/v1/hom/temporary-records/alerts/config` | `RESIDENT_MANAGER` | Điều chỉnh số ngày cảnh báo trước hạn |
| `GET` | `/api/v1/hom/histories` | `RESIDENT_MANAGER` | Tra cứu lịch sử biến động theo nhân khẩu hoặc hộ gia đình |

### 4. Hồ sơ nhân sự & Danh mục (`UC-HRM-001`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/hrm/departments` | `ADMIN` | Danh sách bộ phận |
| `POST` | `/api/v1/hrm/departments` | `ADMIN` | Tạo bộ phận mới |
| `PUT` | `/api/v1/hrm/departments/{id}` | `ADMIN` | Cập nhật bộ phận |
| `GET` | `/api/v1/hrm/job-positions` | `ADMIN` | Danh sách chức danh |
| `POST` | `/api/v1/hrm/job-positions` | `ADMIN` | Tạo chức danh mới |
| `PUT` | `/api/v1/hrm/job-positions/{id}` | `ADMIN` | Cập nhật chức danh |
| `GET` | `/api/v1/hrm/employees` | `ADMIN` | Tra cứu hồ sơ nhân sự theo từ khóa, CCCD chính xác, trạng thái |
| `GET` | `/api/v1/hrm/employees/{id}` | `ADMIN` | Xem chi tiết hồ sơ nhân sự |
| `POST` | `/api/v1/hrm/employees` | `ADMIN` | Tạo hồ sơ nhân sự (mã hóa CCCD bằng AES-GCM, lưu chỉ mục HMAC) |
| `PUT` | `/api/v1/hrm/employees/{id}` | `ADMIN` | Cập nhật thông tin và trạng thái làm việc (`WORKING`, `ON_LEAVE`, `RESIGNED`) |
| `DELETE` | `/api/v1/hrm/employees/{id}` | `ADMIN` | Xóa mềm sang `RESIGNED` (từ chối `409` nếu hồ sơ đang gắn với tài khoản) |

### 5. Thu phí, Kỳ thu, Thanh toán & Bảng kê (`UC-FIN-001` .. `UC-FIN-008`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/fin/fee-types` | `ADMIN`, `ACCOUNTANT` | Danh sách loại khoản thu (`SVC`, `MGMT`, `PRK`, `DONATE`...) |
| `GET` | `/api/v1/fin/fee-types/{id}` | `ADMIN`, `ACCOUNTANT` | Chi tiết loại khoản thu |
| `POST` | `/api/v1/fin/fee-types` | `ACCOUNTANT` | Thêm loại khoản thu mới |
| `PUT` | `/api/v1/fin/fee-types/{id}` | `ACCOUNTANT` | Cập nhật tên và mô tả loại khoản thu |
| `PATCH` | `/api/v1/fin/fee-types/{id}/deactivate` | `ACCOUNTANT` | Ngừng sử dụng loại khoản thu |
| `GET` | `/api/v1/fin/fee-policies` | `ADMIN`, `ACCOUNTANT` | Tra cứu, lọc phân trang chính sách tính phí |
| `GET` | `/api/v1/fin/fee-types/{feeTypeId}/policies` | `ADMIN`, `ACCOUNTANT` | Lịch sử các phiên bản chính sách của một loại khoản thu |
| `GET` | `/api/v1/fin/fee-policies/{id}` | `ADMIN`, `ACCOUNTANT` | Chi tiết một bản ghi chính sách tính phí |
| `POST` | `/api/v1/fin/fee-policies` | `ADMIN` | Tạo phiên bản chính sách tính phí mới (kiểm tra chống chồng lấn) |
| `PATCH` | `/api/v1/fin/fee-policies/{id}/end` | `ADMIN` | Kết thúc hiệu lực một chính sách tính phí |
| `GET` / `POST` | `/api/v1/fin/billing-cycles` | `ADMIN`, `ACCOUNTANT` | Quản lý kỳ thu định kỳ và đợt đóng góp tự nguyện (`UC-FIN-003`) |
| `POST` | `/api/v1/fin/billing-cycles/{id}/generate` | `ACCOUNTANT` | Xem trước & sinh nghĩa vụ thu kèm Snapshot đơn giá/diện tích/phương tiện (`UC-FIN-004`) |
| `GET` / `POST` | `/api/v1/fin/payments`, `/api/v1/fin/payments/{id}/void` | `ACCOUNTANT` | Ghi nhận thanh toán, kiểm soát khóa lạc quan & hủy biên lai (`UC-FIN-005`, `UC-FIN-006`) |
| `GET` | `/api/v1/fin/debts`, `/api/v1/fin/statements/export` | `ADMIN`, `ACCOUNTANT` | Theo dõi công nợ và xuất bảng kê/thông báo thu phí PDF/Excel (`UC-FIN-007`, `UC-FIN-008`) |

### 6. Phương tiện & Thẻ gửi xe (`UC-PRK-001` .. `UC-PRK-004`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` / `POST` / `PATCH` | `/api/v1/prk/vehicles/**` | `RESIDENT_MANAGER` | Quản lý danh sách phương tiện nội bộ, trạng thái hoạt động và lịch sử (`UC-PRK-001`) |
| `GET` / `POST` | `/api/v1/prk/registrations/**` | `RESIDENT_MANAGER` | Tiếp nhận, phê duyệt hoặc từ chối hồ sơ đăng ký gửi xe (`UC-PRK-002`) |
| `GET` / `POST` | `/api/v1/prk/cards/**` | `RESIDENT_MANAGER` | Cấp phát, thu hồi và báo mất thẻ gửi xe gắn với phương tiện (`UC-PRK-003`, `UC-PRK-004`) |

### 7. Tra cứu tổng hợp & Báo cáo thống kê (`UC-REP-001` .. `UC-REP-004`)

| Phương thức | Đường dẫn | Quyền truy cập | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/rep/fee-statistics/**` | `ADMIN`, `ACCOUNTANT` | Thống kê kết quả thu phí định kỳ & đóng góp tự nguyện kèm xuất CSV (`UC-REP-001`) |
| `GET` | `/api/v1/rep/unified-search?query=...` | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` | Tra cứu nhanh theo mã căn hộ hoặc CCCD/CMND (lọc khối Cư trú/Công nợ/Phương tiện theo vai trò) |
| `GET` | `/api/v1/rep/resident-reports?period=...` | `ADMIN`, `RESIDENT_MANAGER` | Báo cáo tổng hợp hộ, nhân khẩu, giới tính, nhóm tuổi (`LC1`), tạm trú/tạm vắng và biến động trong tháng (`UC-REP-003`) |
| `GET` | `/api/v1/rep/resident-reports/export` | `ADMIN`, `RESIDENT_MANAGER` | Xuất báo cáo nhân khẩu & biến động ra Excel (`.xlsx`) hoặc PDF (`.pdf`) theo biểu mẫu `GENERAL` / `AUTHORITY` kèm ghi Audit Log (`UC-REP-004`) |

---

## Cấu hình môi trường và Profile

### Profile `dev` (mặc định)

Sử dụng H2 In-Memory ở chế độ tương thích MySQL, tự động cập nhật schema qua Hibernate (`ddl-auto: update`), không yêu cầu cài đặt cơ sở dữ liệu rời:

```powershell
cd backend
mvn spring-boot:run
```

### Profile `prod` (MySQL 8.0 + Flyway)

Khởi tạo cơ sở dữ liệu MySQL (có thể dùng `docker compose -f ../infra/docker/docker-compose.yml up -d`):

```sql
CREATE DATABASE bluemoon_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'bluemoon_user'@'localhost' IDENTIFIED BY 'bluemoon_pass';
GRANT ALL PRIVILEGES ON bluemoon_db.* TO 'bluemoon_user'@'localhost';
FLUSH PRIVILEGES;
```

Thiết lập các biến môi trường chính trước khi chạy với `SPRING_PROFILES_ACTIVE=prod`:

| Biến môi trường | Mặc định (`dev`) | Ý nghĩa |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8080` | Cổng HTTP của ứng dụng |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `3306` / `bluemoon_db` | Kết nối MySQL ở profile `prod` |
| `DB_USERNAME` / `DB_PASSWORD` | `bluemoon_user` / `bluemoon_pass` | Tài khoản cơ sở dữ liệu MySQL |
| `JWT_SECRET` | *(khóa dev >= 64 byte)* | Khóa ký JWT thuật toán HS512 |
| `JWT_EXPIRATION_MS` | `86400000` | Thời hạn hiệu lực token (mặc định 24 giờ) |
| `MAX_FAILED_ATTEMPTS` | `5` | Số lần sai mật khẩu liên tiếp trước khi khóa tạm |
| `LOCKOUT_DURATION_MINUTES` | `15` | Thời gian khóa tạm tài khoản (phút) |
| `BOOTSTRAP_ADMIN_USERNAME` | `admin` | Tên đăng nhập quản trị viên khởi tạo lần đầu |
| `BOOTSTRAP_ADMIN_PASSWORD` | `Admin@12345` | Mật khẩu khởi tạo ban đầu (`mustChangePassword = true`) |
| `HOM_UNIT_CODE_REGEX` | `^[A-Z]\d{3,4}$` | Biểu thức kiểm tra định dạng mã căn hộ |
| `NATIONAL_ID_AES_KEY` | *(khóa dev)* | Khóa mã hóa đối xứng AES-GCM cho số CCCD/CMND |
| `NATIONAL_ID_HMAC_KEY` | *(khóa dev)* | Khóa băm HMAC-SHA256 phục vụ tra cứu chính xác CCCD/CMND |

Đóng gói và chạy tệp JAR:

```powershell
mvn clean package
java -jar target/bluemoon-backend-1.0.0-SNAPSHOT.jar
```
