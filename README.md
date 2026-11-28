# BlueMoon – Hệ Thống Quản Lý Chung Cư (IT3180 – Nhóm 11)

> **Môn học:** IT3180 – Thiết kế và Xây dựng Phần mềm (Học kỳ 20261)  
> **Kiến trúc:** Modular Monolith (Spring Boot 3.3.5, Java 21, H2 In-Memory / MySQL 8.0)  
> **Khách hàng giả định:** Ban Quản Trị & Ban Quản Lý Chung Cư BlueMoon  

---

## ⚡ Hướng Dẫn Nhanh Cho Dev Mới Clone Về (Bắt đầu trong 1 phút)

> 💡 **Tóm tắt 5 điều cần biết trước khi code:**
> 1. **Cần cài gì?** Chỉ cần cài đúng 2 thứ: **Java JDK 21** và **Maven 3.9+**. Database **KHÔNG cần cài gì cả** vì mặc định hệ thống đã tích hợp sẵn H2 In-Memory tự tạo bảng và nạp dữ liệu mẫu ban đầu.
> 2. **Khởi động server:** Nhấp đúp chuột vào file 👉 **`run-backend.bat`** (ở thư mục gốc) là server chạy ngay trên cổng `8080`.
> 3. **Kiểm thử hệ thống:** Mở trình duyệt vào **`http://localhost:8080`** (hoặc nhấp đúp file **`test-portal.html`**) để test tự động các API và chức năng.
> 4. **Bắt đầu code module của bạn:**
>    - Mở thư mục `backend/` bằng IntelliJ IDEA hoặc VS Code.
>    - Tạo nhánh Git riêng: `git checkout -b feature/<ten_module>` (Ví dụ: `feature/hom`, `feature/fin`).
>    - **Tuyệt đối không push code trực tiếp lên nhánh `main`**.
> 5. **Kết nối với module Auth & Audit (AAS):** Đọc file 📘 [docs/AAS_Integration_Guide.md](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/docs/AAS_Integration_Guide.md) để biết cách ghi log `AuditLogger`, phân quyền `@PreAuthorize`, và tích hợp với tài khoản người dùng.

---

## 🛠️ Yêu Cầu Môi Trường Cài Đặt (Prerequisites)

Các thành viên khi clone mã nguồn dự án về máy cần chuẩn bị các công cụ sau:

| Công cụ | Phiên bản yêu cầu | Mục đích | Hướng dẫn & Link tải chính thức |
| :--- | :--- | :--- | :--- |
| **Java JDK** | **JDK 21 LTS** *(Bắt buộc)* | Nền tảng biên dịch & thực thi Backend | Tải bản [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21) hoặc [Amazon Corretto 21](https://docs.aws.amazon.com/corretto/latest/corretto-21-ug/downloads-list.html) (chọn bản cài `.msi` cho Windows để tự động gán PATH). |
| **Apache Maven** | **3.9.x+** *(Bắt buộc)* | Quản lý dependencies & build dự án | Tải file zip tại [Apache Maven Download](https://maven.apache.org/download.cgi), giải nén và thêm đường dẫn `apache-maven/bin` vào biến môi trường `Path`. |
| **Git** | **2.40+** | Quản lý mã nguồn & phân nhánh nhóm | Tải tại [git-scm.com](https://git-scm.com/). |
| **Database** | *Tự động có sẵn* | Lưu trữ dữ liệu hệ thống | **Khi phát triển & test cục bộ:** 👉 **Không cần cài MySQL**, ứng dụng tự khởi tạo **H2 Database In-Memory** với tài khoản mẫu ban đầu.<br>*(Chỉ khi triển khai staging/production mới cần cài MySQL 8.0+)*. |
| **IDE khuyên dùng** | IntelliJ / VS Code | Công cụ viết code | **IntelliJ IDEA** (Community hoặc Ultimate - hỗ trợ Spring Boot tốt nhất) hoặc **VS Code** (cài extension *Extension Pack for Java*). |

### 🔍 Kiểm tra nhanh máy tính đã đủ điều kiện:
Mở cửa sổ Command Prompt (`cmd`) hoặc PowerShell, gõ:
```bash
java -version
# Kỳ vọng: openjdk version "21.x.x" ...

mvn -version
# Kỳ vọng: Apache Maven 3.9.x ...
```

---

## 🚀 Hướng Dẫn Khởi Chạy Nhanh Cho Thành Viên Mới (Quick Start)

### Bước 1: Mở dự án trong IDE
- Mở **IntelliJ IDEA** hoặc **VS Code** $\rightarrow$ Chọn **Open** $\rightarrow$ Trỏ tới thư mục `backend/` (nơi có file `pom.xml`).
- IDE sẽ tự động đọc `pom.xml` và tải tất cả thư viện về máy trong lần đầu mở.

### Bước 2: Khởi động Backend
Bạn có thể chọn **1 trong 2 cách** sau:

- **Cách 1 (Nhanh nhất - 1 Click):**
  Nhấp đúp chuột vào file:
  👉 **`run-backend.bat`** (ở thư mục gốc)

- **Cách 2 (Dùng lệnh terminal):**
  ```powershell
  cd backend
  mvn spring-boot:run
  ```
> Server sẽ khởi động tại địa chỉ: `http://localhost:8080` (sẵn sàng trong 3 - 5 giây).

### Bước 3: Kiểm thử trực tiếp không cần cài Postman
- Truy cập trình duyệt tại: **`http://localhost:8080`**
- Hoặc nhấp đúp chuột vào file: 👉 **`test-portal.html`**
- Trên portal đã tích hợp sẵn:
  - Nút **"1-Click Run All Sprint 1 Scenarios"** để chạy tự động toàn bộ luồng Use Case.
  - Form kiểm thử từng chức năng: Đăng nhập, Đổi mật khẩu lần đầu, Quản lý tài khoản (CRUD), Kiểm tra phân quyền RBAC (ADMIN, ACCOUNTANT, RESIDENT_MANAGER), Khóa tài khoản sau 5 lần sai pass.

### Bước 4: Chạy toàn bộ Automated Unit & Integration Tests
Trước khi tạo commit hoặc merge code, bắt buộc chạy kiểm thử:
```powershell
cd backend
mvn clean test
```
*Tiêu chuẩn Sprint 1:* **100% tests PASS (44/44 tests)**, 0 lỗi, 0 thất bại.

---

## 📚 Tài Liệu Kỹ Thuật & Tích Hợp Giữa Các Module

Dự án được xây dựng theo kiến trúc **Modular Monolith**, các module giao tiếp trực tiếp qua Java interfaces trong cùng 1 process để tối ưu hiệu năng:

| Tài liệu | Đối tượng & Mục đích |
| :--- | :--- |
| 📘 **[docs/AAS_Integration_Guide.md](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/docs/AAS_Integration_Guide.md)** | **Hướng dẫn tích hợp AAS:** Dành cho các thành viên phụ trách module **HOM, HRM, FIN, PRK, REP** và **JavaFX Desktop Client** để kết nối bảo mật, ghi nhật ký kiểm toán `AuditLogger`, phân quyền `@PreAuthorize`, và gọi API. |
| 🛠️ **[backend/README.md](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/backend/README.md)** | Chi tiết cấu hình các profile `dev` (H2), `prod` (MySQL 8.0 + Flyway Migration), biến môi trường JWT, CORS, và Docker Compose. |
| 🌐 **[test-portal.html](file:///d:/Code/New%20folder/IT3180_20261_Nhom11/test-portal.html)** | Web Portal kiểm thử tương tác trực quan cho toàn bộ chức năng Sprint 1. |

---

## 🏛️ Danh Sách Phân Hệ & Phân Quyền (RBAC)

### 3 Vai trò người dùng chính (BR-AAS-005):
1. **`ADMIN` (Quản trị viên hệ thống):**
   - Quản lý tài khoản người dùng (tạo mới, cập nhật, khóa/mở khóa, reset mật khẩu).
   - Xem nhật ký kiểm toán hệ thống (`audit_logs`).
2. **`ACCOUNTANT` (Kế toán - Module FIN):**
   - Quản lý danh mục thu phí, tạo thông báo phí căn hộ, ghi nhận thanh toán, theo dõi công nợ.
3. **`RESIDENT_MANAGER` (Quản lý cư dân - Module HOM & PRK):**
   - Quản lý thông tin căn hộ, nhân khẩu, tạm trú/tạm vắng, đăng ký phương tiện và thẻ gửi xe.

### Tài khoản mẫu tích hợp sẵn (H2 In-Memory Profile):
| Username | Mật khẩu ban đầu | Vai trò | Trạng thái | Ghi chú |
| :--- | :--- | :--- | :--- | :--- |
| `admin` | `Admin@12345` | `ADMIN` | `ACTIVE` | Tài khoản Quản trị viên tối cao (đã đổi mật khẩu) |
| `ketoan1` | `Default@123` | `ACCOUNTANT` | `ACTIVE` | Bắt buộc đổi mật khẩu khi đăng nhập lần đầu |
| `quanly1` | `Default@123` | `RESIDENT_MANAGER` | `ACTIVE` | Bắt buộc đổi mật khẩu khi đăng nhập lần đầu |

---

## 📐 Quy Ước Làm Việc Nhóm (Git Workflow & Conventions)

Để dự án chuyên nghiệp, tránh xung đột code (conflict) và giữ lịch sử Git rõ ràng:

### 1. Quy tắc phân nhánh (Branching Strategy):
- **`main`**: Nhánh chính thức chứa code ổn định đã qua kiểm thử. **Tuyệt đối không push code trực tiếp lên `main`**.
- **`feature/<ten-module>`**: Mỗi thành viên tạo nhánh riêng khi phát triển chức năng. Ví dụ:
  - `feature/aas`: Authentication & Authorization Subsystem (Sơn)
  - `feature/hom`: Household & Resident Management
  - `feature/fin`: Finance & Fee Management
  - `feature/prk`: Parking Management
  - `feature/rep`: Reporting & Statistics
  - `feature/javafx-ui`: Giao diện Desktop JavaFX

### 2. Quy trình làm việc hàng ngày:
```bash
# 1. Cập nhật mã nguồn mới nhất từ main
git checkout main
git pull origin main

# 2. Tạo nhánh chức năng mới của bạn
git checkout -b feature/<ten-module>

# 3. Viết code, thêm unit test và chạy kiểm tra trước khi commit
mvn clean test

# 4. Commit với thông điệp rõ ràng theo chuẩn Conventional Commits
git commit -m "feat(hom): implement resident registration API"

# 5. Push nhánh lên GitHub và tạo Pull Request (PR) để nhóm review
git push origin feature/<ten-module>
```

### 3. Chuẩn commit message:
- `feat`: Tính năng mới (ví dụ: `feat(aas): add JWT authentication filter`)
- `fix`: Sửa lỗi (ví dụ: `fix(auth): fix password lockout counter`)
- `test`: Bổ sung hoặc cập nhật test (ví dụ: `test(aas): add 17 integration tests`)
- `docs`: Cập nhật tài liệu (ví dụ: `docs: update integration guide for FIN module`)
- `refactor`: Tái cấu trúc mã nguồn mà không thay đổi nghiệp vụ
- `chore`: Cập nhật cấu hình, dependencies, `.gitignore`
