# Hệ thống Quản lý Chung cư BlueMoon

Mã nguồn học phần **Nhập môn Công nghệ phần mềm (IT3180 - Học kỳ 20261, Mã lớp 172281, Nhóm 11)** tại Trường Công nghệ Thông tin và Truyền thông, Đại học Bách khoa Hà Nội.

Phần mềm phục vụ Ban quản trị chung cư BlueMoon trong công tác quản lý căn hộ, hộ gia đình, nhân khẩu, hồ sơ nhân sự nội bộ, thu phí - công nợ, phương tiện và báo cáo thống kê. Hệ thống gồm **JavaFX Desktop Client** kết nối qua REST API tới **Spring Boot Backend** theo kiến trúc Modular Monolith, lưu trữ tập trung trên MySQL 8.0 (hoặc H2 In-Memory khi phát triển cục bộ).

---

## Cấu trúc kho mã nguồn

```text
IT3180_20261_Nhom11/
├── backend/                        # Spring Boot 3.3.5 REST API (Java 21, JPA, Flyway)
├── desktop-client/                 # Ứng dụng Desktop JavaFX 21 cho nhân sự Ban quản trị
├── docs/
│   ├── AAS_Integration_Guide.md    # Quy ước tích hợp xác thực, phân quyền, Audit Log và hook liên phân hệ
│   ├── api-specs/                  # Đặc tả REST API và bộ request mẫu (.http) cho AAS, HOM, HRM, FIN, REP
│   ├── architecture/               # Sơ đồ kiến trúc, ERD và Class Diagram
│   └── user-guides/                # Tài liệu hướng dẫn vận hành
├── infra/
│   ├── docker/                     # Cấu hình Docker Compose, MySQL 8.0, TLS & script đóng gói
│   └── scripts/hom-migration/      # Công cụ làm sạch và di chuyển dữ liệu cư dân
├── launcher/                       # Mã nguồn trình khởi chạy giao diện Windows (BlueMoon.exe)
├── BlueMoon.exe                    # Ứng dụng khởi chạy 1-click (tự bật Backend + mở Desktop Client)
├── BlueMoon_SRS.docx               # Đặc tả yêu cầu phần mềm (SRS v1.0)
├── WBS.xlsx                        # Bảng phân rã công việc và lộ trình Giai đoạn 1-4
├── run-backend.bat                 # Kịch bản khởi chạy riêng Backend trên Windows
├── run-desktop.bat                 # Kịch bản khởi chạy riêng Desktop Client trên Windows
└── test-portal.html                # Giao diện trình duyệt hỗ trợ kiểm thử nhanh REST API
```

---

## Yêu cầu môi trường

| Công cụ | Phiên bản | Vai trò |
| :--- | :--- | :--- |
| **Java JDK** | 21 LTS | Biên dịch và chạy Backend cùng Desktop Client |
| **Apache Maven** | 3.9+ | Quản lý thư viện phụ thuộc, đóng gói và chạy kiểm thử |
| **MySQL Server** | 8.0+ *(tùy chọn)* | Chỉ cần khi chạy profile `prod`; profile mặc định `dev` dùng H2 In-Memory |
| **Git** | 2.40+ | Quản lý phiên bản mã nguồn |

Kiểm tra phiên bản trên máy trước khi build:

```powershell
java -version
mvn -version
```

---

## Khởi chạy nhanh & Tài khoản chạy thử

### Cách 1: Tải bản `.exe` độc lập từ GitHub Releases (100% Offline, không cần cài Java/Maven)

Tải tệp **`BlueMoon-v2.0.1-Windows-x64.exe`** trong mục **Releases** của repository (hoặc tự đóng gói tại `dist\BlueMoon-v2.0.1-Windows-x64.exe` bằng `launcher\build-release-exe.bat`), sau đó nháy đúp để chạy ngay trên mọi máy Windows 10/11 x64 mà không cần mạng Internet, không cần clone mã nguồn và không cần cài đặt JDK/Maven:

1. Tệp `.exe` đã nhúng sẵn Java 21 Runtime tối giản (`jlink`), gói Backend, JavaFX Desktop Client và bộ dữ liệu mẫu `demo-seed.sql`.
2. Màn hình chờ tối giản (**BLUEMOON** kèm thanh tiến trình mảnh bên dưới) tự giải nén gói chạy cục bộ ở lần mở đầu tiên, khởi động ngầm Backend trên cổng `8080`, mở thẳng cửa sổ **BlueMoon - Quản lý chung cư** và tự động tắt tiến trình Backend khi đóng cửa sổ ứng dụng.

### Cách 2: Chạy từ mã nguồn sau khi clone (`BlueMoon.exe` 28 KB hoặc dòng lệnh)

- **1-Click từ thư mục gốc mã nguồn:** Nháy đúp `BlueMoon.exe` tại thư mục gốc (yêu cầu máy có JDK 21; lần đầu cần Apache Maven để đóng gói `target/`).
- **Chạy tách rời phục vụ phát triển:**
  1. Khởi động Backend (`http://localhost:8080`): `.\run-backend.bat` (hoặc `cd backend` rồi `mvn spring-boot:run`).
  2. Mở cửa sổ mới chạy Desktop Client: `.\run-desktop.bat` (hoặc `cd desktop-client` rồi `mvn javafx:run`).

**Tài khoản mẫu sẵn dùng ngay (không cần đổi mật khẩu lần đầu):**

| Vai trò | Tên đăng nhập | Mật khẩu | Chức năng tiêu biểu để trải nghiệm |
| :--- | :--- | :--- | :--- |
| `ADMIN` | `admin` | `Admin@12345` | Quản lý tài khoản, Nhật ký thao tác, Hồ sơ nhân sự, Chính sách tính phí, Tra cứu tổng hợp 3 phân hệ |
| `RESIDENT_MANAGER` | `quanly` | `Demo@12345` | Căn hộ (`B1501`, `K101` trống để tạo hộ mới), Hộ gia đình, Nhân khẩu, Tạm trú/Tạm vắng, Cảnh báo hết hạn, Phương tiện & Thẻ xe, Báo cáo cư dân tháng |
| `ACCOUNTANT` | `ketoan` | `Demo@12345` | Loại khoản thu, Kỳ thu & Đợt đóng góp (`SVC-2026-12`, `DON-2026-12`), Sinh công nợ & phí xe, Thu/Hủy thanh toán, Bảng kê PDF/Excel, Thống kê |

### Kiểm thử tự động

Chạy toàn bộ unit test và integration test của Backend (299 test case cho `AAS`, `HOM`, `HRM`, `FIN`, `PRK`, `REP` và thành phần dùng chung):

```powershell
cd backend
mvn clean test
```

Kiểm tra biên dịch Desktop Client:

```powershell
cd desktop-client
mvn clean test-compile
```

Ngoài giao diện Desktop, có thể mở `http://localhost:8080` hoặc tệp `test-portal.html` để gửi thử các yêu cầu REST API trực tiếp trên trình duyệt.

---

## Phân quyền hệ thống và tài khoản khởi tạo

Hệ thống chỉ phục vụ nhân sự nội bộ được cấp tài khoản, không mở đăng ký công khai (`BR-AAS-001`). Mỗi tài khoản mang đúng một vai trò hệ thống (`BR-AAS-005`):

| Vai trò | Phạm vi quyền hạn chính |
| :--- | :--- |
| `ADMIN` | Quản lý tài khoản nội bộ và tra cứu/xuất Nhật ký thao tác (`AAS`), quản lý hồ sơ nhân sự và danh mục bộ phận/chức danh (`HRM`), cấu hình chính sách tính phí (`FIN`), tra cứu và xuất danh sách căn hộ/cư dân ở chế độ chỉ đọc (`HOM`), lập/xuất báo cáo nhân khẩu & biến động tháng và tra cứu tổng hợp toàn bộ các khối Cư trú - Công nợ - Phương tiện (`REP`). |
| `RESIDENT_MANAGER` | Thêm, cập nhật, ngừng sử dụng căn hộ; quản lý chủ sở hữu/đại diện thuê, hộ gia đình, chủ hộ, nhân khẩu, tạm trú/tạm vắng, lịch sử biến động và cảnh báo hết hạn (`HOM`); quản lý phương tiện (`PRK`); lập và xuất Excel/PDF báo cáo tổng hợp nhân khẩu & biến động tháng, tra cứu tổng hợp khối Cư trú và Phương tiện (`REP`). |
| `ACCOUNTANT` | Quản lý khoản thu, kỳ thu, nghĩa vụ thu, giao dịch thanh toán và công nợ (`FIN`); tra cứu và xuất danh sách căn hộ/hộ/nhân khẩu phục vụ thu phí (`HOM`); tra cứu tổng hợp khối Cư trú và Công nợ (`REP`, số CCCD/CMND được che dạng `****1234`). |

### Tài khoản mặc định khi khởi động lần đầu

Khi cơ sở dữ liệu chưa có quản trị viên hoạt động, hệ thống tự tạo một tài khoản duy nhất:

- **Tên đăng nhập:** `admin`
- **Mật khẩu tạm:** `Admin@12345`
- **Trạng thái:** `ACTIVE`, `mustChangePassword = true`

Trong lần đăng nhập đầu tiên, `MustChangePasswordFilter` chặn mọi API nghiệp vụ cho tới khi người dùng đổi mật khẩu tại `POST /api/v1/me/change-password`. Sau khi đổi mật khẩu, `ADMIN` vào mục Quản lý tài khoản (hoặc gọi `POST /api/v1/admin/accounts`) để cấp tài khoản cho `RESIDENT_MANAGER` và `ACCOUNTANT`.

---

## Tài liệu tham chiếu

- Đặc tả yêu cầu phần mềm: `BlueMoon_SRS.docx`
- Kế hoạch phân rã công việc: `WBS.xlsx`
- Hướng dẫn tích hợp liên phân hệ và bảo mật: [docs/AAS_Integration_Guide.md](docs/AAS_Integration_Guide.md)
- Tài liệu kỹ thuật Backend: [backend/README.md](backend/README.md)
- Tài liệu kỹ thuật Desktop Client: [desktop-client/README.md](desktop-client/README.md)
- Đặc tả API phân hệ Căn hộ & Cư dân (HOM): [docs/api-specs/hom-api.md](docs/api-specs/hom-api.md)
- Đặc tả API phân hệ Hồ sơ nhân sự (HRM): [docs/api-specs/hrm-api.md](docs/api-specs/hrm-api.md)
- Đặc tả API Loại khoản thu & Chính sách tính phí (FIN): [docs/api-specs/fin-policy-api.md](docs/api-specs/fin-policy-api.md)
- Đặc tả API Tra cứu tổng hợp đa phân hệ (REP): [docs/api-specs/rep-unified-search-api.md](docs/api-specs/rep-unified-search-api.md)
- Đặc tả API Báo cáo tổng hợp nhân khẩu & biến động tháng (REP/HOM): [docs/api-specs/rep-resident-report-api.md](docs/api-specs/rep-resident-report-api.md)
- Thiết kế kỹ thuật phân hệ Căn hộ & Cư dân (HOM): [docs/architecture/hom-design.md](docs/architecture/hom-design.md)
- Thiết kế kỹ thuật phân hệ Báo cáo nhân khẩu tháng (REP-003 & REP-004): [docs/architecture/rep-resident-report-design.md](docs/architecture/rep-resident-report-design.md)
- Báo cáo đánh giá an toàn thông tin & tối ưu hiệu năng 50 CCU (WBS 4.1): [docs/user-guides/Phase4_Security_Performance_Report.md](docs/user-guides/Phase4_Security_Performance_Report.md)
- Hướng dẫn triển khai & báo cáo xác minh Production (WBS 4.2.2): [docs/deployment/Phase4_Production_Deployment_Guide.md](docs/deployment/Phase4_Production_Deployment_Guide.md), [docs/deployment/Phase4_Deployment_Verification_Report.md](docs/deployment/Phase4_Deployment_Verification_Report.md)
- Tài liệu hướng dẫn sử dụng cho nhân sự BQT theo vai trò (WBS 4.3.1): [docs/user-guides/BlueMoon_User_Manual.md](docs/user-guides/BlueMoon_User_Manual.md)
- Hướng dẫn vận hành & đào tạo chuyển giao Ban Quản Trị (WBS 4.3.2): [docs/user-guides/BQT_Operations_Training_Guide.md](docs/user-guides/BQT_Operations_Training_Guide.md)
- Giáo trình & kịch bản thực hành đào tạo BQT theo vai trò (WBS 4.3.2): [docs/user-guides/Phase4_BQT_Training_Curriculum.md](docs/user-guides/Phase4_BQT_Training_Curriculum.md)
- Checklist sẵn sàng & biên bản nghiệm thu đào tạo – chuyển giao (WBS 4.3): [docs/user-guides/Phase4_Training_Handover_Checklist.md](docs/user-guides/Phase4_Training_Handover_Checklist.md)
- Hồ sơ bàn giao hệ thống & biên bản nghiệm thu chính thức Milestone 3 (WBS 4.3.3): [docs/user-guides/Phase4_System_Acceptance_Handover_Report.md](docs/user-guides/Phase4_System_Acceptance_Handover_Report.md)

---

## Quy trình làm việc nhóm trên Git

1. Không đẩy commit trực tiếp lên nhánh `main` khi phát triển tính năng riêng lẻ; tách nhánh từ `main` theo mẫu `feature/<phan-he>` hoặc `fix/<mo-ta-ngan>`.
2. Trước khi tạo Pull Request, chạy `mvn clean test` tại `backend/` và `mvn clean test-compile` tại `desktop-client/` để bảo đảm không làm gãy bản dựng.
3. Đặt thông điệp commit theo quy ước Conventional Commits:
   - `feat(<scope>): ...` cho chức năng mới
   - `fix(<scope>): ...` khi sửa lỗi nghiệp vụ hoặc tích hợp
   - `test(<scope>): ...` khi bổ sung hoặc chỉnh sửa kiểm thử
   - `docs(<scope>): ...` khi cập nhật tài liệu
   - `refactor(<scope>): ...` khi tái cấu trúc mã nguồn giữ nguyên hành vi
   - `chore(<scope>): ...` khi thay đổi cấu hình build hoặc công cụ
