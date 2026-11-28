# BlueMoon – Hệ Thống Quản Lý Chung Cư (IT3180 – Nhóm 11)
**Học kỳ:** 20261 | **Môn học:** IT3180 – Thiết kế và Xây dựng Phần mềm  
**Kiến trúc:** Modular Monolith (Spring Boot 3.3.5, Java 21, MySQL 8.0 / H2 In-Memory)

---

## 🚀 Hướng Dẫn Chạy Nhanh & Test (Quick Start)

### 1. Khởi động Backend (Không cần cài MySQL)
* Nhấp đúp chuột vào file:
  👉 **`run-backend.bat`**
* Server sẽ khởi động trên cổng **`8080`** sử dụng database H2 In-Memory sẵn sàng trong 3 giây.

### 2. Kiểm thử trực quan trên Web Portal
* Nhấp đúp chuột vào file:
  👉 **`test-portal.html`** *(hoặc mở trình duyệt truy cập `http://localhost:8080`)*
* Bấm các nút kịch bản 1-Click để kiểm tra tự động tất cả các luồng Use Case của Sprint 1.

### 3. Chạy toàn bộ 44 Automated Tests
Mở PowerShell chạy lệnh:
```powershell
$env:JAVA_HOME = "D:\Tools\jdk21"
$env:Path = "D:\Tools\jdk21\bin;D:\Tools\apache-maven\bin;" + $env:Path
cd "backend"
mvn clean test
```
*Kết quả: **44 / 44 tests PASS (100%)**, 0 failures, 0 errors.*

---

## 📚 Tài Liệu Hướng Dẫn & Tích Hợp

| Tài liệu | Mô tả |
|----------|-------|
| 📘 [docs/AAS_Integration_Guide.md](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/docs/AAS_Integration_Guide.md) | **Tài liệu kết nối module:** Hướng dẫn các module HOM, HRM, FIN, PRK, REP gọi `AuditLogger`, hook `EmployeeExistenceChecker`, phân quyền `@PreAuthorize` và API Contract cho JavaFX Desktop |
| 📋 [docs/Sprint1_UAT_TestPlan.md](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/docs/Sprint1_UAT_TestPlan.md) | Kịch bản kiểm thử First UAT cho Milestone 1 (17 test cases, ma trận RBAC, bảng NFR) |
| 🛠️ [backend/README.md](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/backend/README.md) | Hướng dẫn chi tiết cấu hình backend, biến môi trường MySQL/TLS, Docker Compose |
| 🌐 [test-portal.html](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/test-portal.html) | Giao diện Web Portal kiểm thử trực tiếp các API của AAS |

---

## 🏛️ Cấu Trúc Module & Phân Quyền Hệ Thống

### 3 Vai trò người dùng (System Roles - BR-AAS-005):
1. **`ADMIN` (Quản trị viên hệ thống):** Toàn quyền quản lý tài khoản, cấu hình hệ thống, xem nhật ký kiểm toán.
2. **`ACCOUNTANT` (Kế toán):** Quản lý hóa đơn, thu phí dịch vụ, công nợ cư dân.
3. **`RESIDENT_MANAGER` (Quản lý cư dân):** Quản lý căn hộ, cư dân, tạm trú/tạm vắng, thẻ gửi xe.

### Quy định bảo mật cốt lõi:
* Mật khẩu băm an toàn bằng **BCrypt (strength 12)**.
* Xác thực Stateless REST API bằng **JWT (HS512)**.
* Sai mật khẩu 5 lần liên tiếp $\rightarrow$ **Khóa tạm thời 15 phút** (`LOCKED`).
* Bắt buộc đổi mật khẩu khi đăng nhập lần đầu (`must_change_password = true`).
* Bảng nhật ký kiểm toán **Audit Log bất biến (Append-only)** lưu với transaction độc lập `REQUIRES_NEW`.
