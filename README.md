# Hệ thống Quản lý Chung cư BlueMoon

Mã nguồn học phần **Nhập môn Công nghệ phần mềm (IT3180 – Học kỳ 20261, Nhóm 11)** tại Trường Công nghệ Thông tin và Truyền thông, Đại học Bách khoa Hà Nội.

Phần mềm phục vụ Ban quản trị chung cư BlueMoon trong công tác quản lý căn hộ, hộ gia đình, nhân khẩu, hồ sơ nhân sự nội bộ, thu phí – công nợ, phương tiện và báo cáo thống kê. Hệ thống gồm **JavaFX Desktop Client** kết nối qua REST API tới **Spring Boot Backend** theo kiến trúc Modular Monolith, lưu trữ tập trung trên MySQL 8.0 (hoặc H2 In-Memory khi phát triển cục bộ).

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
│   └── docker/docker-compose.yml   # Cấu hình khởi tạo MySQL 8.0 và dịch vụ hạ tầng
├── BlueMoon_SRS.docx               # Đặc tả yêu cầu phần mềm (SRS v1.0)
├── WBS.xlsx                        # Bảng phân rã công việc và lộ trình Sprint 1–3
├── run-backend.bat                 # Kịch bản khởi chạy nhanh Backend trên Windows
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

## Khởi chạy cục bộ

### 1. Chạy Backend (`http://localhost:8080`)

Chạy trực tiếp bằng kịch bản Windows ở thư mục gốc:

```powershell
.\run-backend.bat
```

Hoặc chạy qua Maven:

```powershell
cd backend
mvn spring-boot:run
```

Ở profile mặc định `dev`, ứng dụng tự khởi tạo cơ sở dữ liệu H2 trong bộ nhớ và tạo tài khoản quản trị ban đầu theo cấu hình `AdminBootstrapRunner`.

### 2. Chạy Desktop Client (JavaFX)

Mở một cửa sổ dòng lệnh mới sau khi Backend đã lắng nghe trên cổng `8080`:

```powershell
cd desktop-client
mvn javafx:run
```

Nếu Backend đặt tại địa chỉ khác, truyền tham số `-Dbluemoon.api=http://host:port` hoặc đặt biến môi trường `BLUEMOON_API`.

### 3. Kiểm thử tự động

Chạy toàn bộ unit test và integration test của Backend (127 test case cho AAS, HOM, HRM, FIN, REP và thành phần dùng chung):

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
| `ADMIN` | Quản lý tài khoản nội bộ và tra cứu/xuất Nhật ký thao tác (`AAS`), quản lý hồ sơ nhân sự và danh mục bộ phận/chức danh (`HRM`), cấu hình chính sách tính phí (`FIN`), tra cứu và xuất danh sách căn hộ/cư dân ở chế độ chỉ đọc (`HOM`), lập/xuất báo cáo nhân khẩu & biến động tháng và tra cứu tổng hợp toàn bộ các khối Cư trú – Công nợ – Phương tiện (`REP`). |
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
- Tài liệu hướng dẫn sử dụng cho nhân sự BQT theo vai trò (WBS 4.3.1): [docs/user-guides/BlueMoon_User_Manual.md](docs/user-guides/BlueMoon_User_Manual.md)
- Hướng dẫn vận hành & đào tạo chuyển giao Ban Quản Trị (WBS 4.3.2): [docs/user-guides/BQT_Operations_Training_Guide.md](docs/user-guides/BQT_Operations_Training_Guide.md)
- Giáo trình & kịch bản thực hành đào tạo BQT theo vai trò (WBS 4.3.2): [docs/user-guides/Phase4_BQT_Training_Curriculum.md](docs/user-guides/Phase4_BQT_Training_Curriculum.md)
- Checklist sẵn sàng & biên bản nghiệm thu đào tạo – chuyển giao (WBS 4.3): [docs/user-guides/Phase4_Training_Handover_Checklist.md](docs/user-guides/Phase4_Training_Handover_Checklist.md)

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
