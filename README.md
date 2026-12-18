# Hệ thống Quản lý Chung cư BlueMoon

Mã nguồn học phần **Nhập môn Công nghệ phần mềm (IT3180 - Học kỳ 20261, Mã lớp 172281, Nhóm 11)** tại Trường Công nghệ Thông tin và Truyền thông, Đại học Bách khoa Hà Nội.

Phần mềm phục vụ Ban Quản trị chung cư BlueMoon trong công tác quản lý căn hộ, hộ gia đình, nhân khẩu, hồ sơ nhân sự nội bộ, thu phí - công nợ, phương tiện bãi đỗ và báo cáo thống kê. Hệ thống gồm **JavaFX 21 Desktop Client** kết nối qua REST API tới **Spring Boot 3.3.5 Backend** theo kiến trúc Modular Monolith, lưu trữ tập trung trên MySQL 8.0 (hoặc H2 In-Memory khi chạy thử cục bộ).

---

## Cấu trúc kho mã nguồn

```text
IT3180_20261_Nhom11/
├── backend/                        # Máy chủ Spring Boot 3.3.5 REST API (Java 21, JPA, Flyway V1-V10)
├── desktop-client/                 # Ứng dụng trạm JavaFX 21 phân quyền 3 vai trò cho Ban Quản trị
├── docs/                           # Tài liệu kỹ thuật, đặc tả API, kiểm thử & hướng dẫn vận hành
│   ├── requirements/               # Biên bản khảo sát nghiệp vụ & quy chuẩn biểu mẫu báo cáo
│   ├── architecture/               # Thiết kế kiến trúc, tích hợp liên phân hệ & thiết kế module
│   ├── api-specs/                  # Đặc tả hợp đồng REST API & bộ request mẫu (.http)
│   ├── deployment/                 # Hướng dẫn triển khai Production Docker, TLS & sao lưu CSDL
│   ├── qa-reports/                 # Báo cáo kiểm thử bảo mật OWASP, hiệu năng 50 CCU & nghiệm thu
│   └── user-guides/                # Cẩm nang sử dụng & giáo trình đào tạo Ban Quản trị
├── infra/
│   ├── docker/                     # Cấu hình Docker Compose Production, MySQL 8.0 TLS & sao lưu
│   └── scripts/hom-migration/      # Công cụ Python làm sạch và di chuyển dữ liệu cư dân
├── launcher/                       # Mã nguồn C# trình khởi chạy Windows & script đóng gói jlink JRE 21
└── BlueMoon.exe                    # Ứng dụng khởi chạy 1-click trên Windows (tự bật Backend + mở UI)
```

---

## Khởi chạy nhanh & Tài khoản chạy thử

### Cách 1: Tải bản `.exe` độc lập từ GitHub Releases (100% Offline, không cần cài Java/Maven)

Tải tệp **`BlueMoon-v2.0.1-Windows-x64.exe`** trong mục **Releases** của repository (hoặc tự đóng gói tại `dist\BlueMoon-v2.0.1-Windows-x64.exe` bằng `launcher\build-release-exe.bat`), sau đó nhấp đúp để chạy ngay trên mọi máy Windows 10/11 x64 mà không cần mạng Internet, không cần clone mã nguồn và không cần cài đặt JDK/Maven:

1. Tệp `.exe` đã nhúng sẵn Java 21 Runtime tối giản (`jlink`), gói Backend, JavaFX Desktop Client và bộ dữ liệu mẫu `demo-seed.sql`.
2. Màn hình chờ tối giản (**BLUEMOON** kèm thanh tiến trình mảnh bên dưới) tự giải nén gói chạy cục bộ ở lần mở đầu tiên, khởi động ngầm Backend trên cổng `8080`, mở thẳng cửa sổ **BlueMoon - Quản lý chung cư** và tự động dừng sạch tiến trình Backend khi đóng cửa sổ ứng dụng.

### Cách 2: Biên dịch và chạy từ mã nguồn

Yêu cầu môi trường phát triển: **Java JDK 21 LTS**, **Apache Maven 3.9+**, **Git 2.40+** (và **MySQL 8.0+** hoặc Docker khi chạy profile `prod`).

- **Chạy 1-Click ngay từ thư mục gốc mã nguồn (Windows):** Nhấp đúp tệp `BlueMoon.exe` tại thư mục gốc (lần đầu trình khởi chạy tự gọi Maven đóng gói `target/` nếu chưa có, sau đó bật Backend kèm `demo-seed.sql` và mở giao diện Desktop).
- **Chạy tách rời từng tiến trình bằng Maven (mọi hệ điều hành):**
  1. Khởi động Backend kèm dữ liệu mẫu tại `http://localhost:8080`:
     ```powershell
     cd backend
     mvn spring-boot:run "-Dspring-boot.run.arguments=--app.demo-seed.enabled=true"
     ```
  2. Mở cửa sổ dòng lệnh thứ hai chạy giao diện JavaFX Desktop:
     ```powershell
     cd desktop-client
     mvn javafx:run
     ```

### Tài khoản mẫu nạp sẵn (dùng ngay không cần đổi mật khẩu lần đầu)

| Vai trò | Tên đăng nhập | Mật khẩu | Chức năng tiêu biểu để trải nghiệm |
| :--- | :--- | :--- | :--- |
| `ADMIN` | `admin` | `Admin@12345` | Quản lý tài khoản, Nhật ký thao tác, Hồ sơ nhân sự, Chính sách tính phí, Tra cứu tổng hợp 3 phân hệ |
| `RESIDENT_MANAGER` | `quanly` | `Demo@12345` | Căn hộ (`B1501`, `K101` trống để tạo hộ mới), Hộ gia đình, Đổi chủ hộ, Nhân khẩu, Tạm trú/Tạm vắng, Cảnh báo hết hạn, Phương tiện & Thẻ xe, Báo cáo cư dân |
| `ACCOUNTANT` | `ketoan` | `Demo@12345` | Loại khoản thu, Kỳ thu & Đợt đóng góp (`SVC-2026-12`, `DON-2026-12`), Sinh công nợ Snapshot & phí xe, Thu/Hủy thanh toán, Bảng kê PDF/Excel, Thống kê |

---

## Kiểm thử tự động

Chạy toàn bộ bộ kiểm thử đơn vị và tích hợp của Backend (`AAS`, `HOM`, `HRM`, `FIN`, `PRK`, `REP` và thành phần dùng chung):

```powershell
cd backend
mvn clean test
```

Kiểm tra biên dịch ứng dụng Desktop Client:

```powershell
cd desktop-client
mvn clean test-compile
```

---

## Phân quyền hệ thống và tài khoản khởi tạo

Hệ thống phục vụ nhân sự nội bộ Ban Quản trị được cấp tài khoản, không mở đăng ký công khai (`BR-AAS-001`). Mỗi tài khoản mang đúng một vai trò hệ thống (`BR-AAS-005`):

| Vai trò | Phạm vi quyền hạn chính |
| :--- | :--- |
| `ADMIN` | Quản lý tài khoản nội bộ và tra cứu/xuất Nhật ký thao tác (`AAS`), quản lý hồ sơ nhân sự và danh mục bộ phận/chức danh (`HRM`), cấu hình chính sách tính phí (`FIN`), xem và xuất danh sách căn hộ/cư dân chỉ đọc (`HOM`), lập báo cáo nhân khẩu & biến động tháng và tra cứu tổng hợp cả 3 khối Cư trú - Công nợ - Phương tiện (`REP`). |
| `RESIDENT_MANAGER` | Thêm, cập nhật, ngừng sử dụng căn hộ; quản lý chủ sở hữu/đại diện thuê, hộ gia đình, đổi chủ hộ, nhân khẩu, tạm trú/tạm vắng, lịch sử biến động và cảnh báo hết hạn (`HOM`); quản lý phương tiện & thẻ gửi xe (`PRK`); lập báo cáo nhân khẩu tháng và tra cứu tổng hợp khối Cư trú + Phương tiện (`REP`). |
| `ACCOUNTANT` | Quản lý loại khoản thu, kỳ thu, nghĩa vụ thu, giao dịch thanh toán, hủy biên lai sai và xuất bảng kê (`FIN`); xem danh sách căn hộ/hộ/nhân khẩu phục vụ đối soát (`HOM`); tra cứu tổng hợp khối Cư trú + Công nợ (`REP`, số CCCD/CMND tự động che dạng `****1234`). |

Khi khởi động trên cơ sở dữ liệu trống chưa có dữ liệu mẫu, hệ thống tự khởi tạo tài khoản quản trị mặc định `admin` / `Admin@12345` với cờ `mustChangePassword = true` bắt buộc đổi mật khẩu ở lần đăng nhập đầu tiên trước khi cấp tài khoản cho các vai trò khác.

---

## Hệ thống tài liệu kỹ thuật

Xem mục lục đầy đủ tại **[docs/README.md](docs/README.md)**:

- **Kiến trúc & Tích hợp:** [Quy ước tích hợp liên phân hệ & bảo mật](docs/architecture/aas-integration-guide.md), [Thiết kế HOM](docs/architecture/hom-design.md), [Thiết kế Báo cáo nhân khẩu](docs/architecture/rep-resident-report-design.md), [Tài liệu Backend](backend/README.md), [Tài liệu Desktop Client](desktop-client/README.md)
- **Đặc tả REST API:** [HOM](docs/api-specs/hom-api.md), [HRM](docs/api-specs/hrm-api.md), [Chính sách phí FIN](docs/api-specs/fin-policy-api.md), [Vận hành thu phí FIN](docs/api-specs/fin-operations-api.md), [Tra cứu tổng hợp REP](docs/api-specs/rep-unified-search-api.md), [Báo cáo cư dân REP](docs/api-specs/rep-resident-report-api.md), [Xuất biểu mẫu REP](docs/api-specs/rep-export-api.md)
- **Kiểm thử, Triển khai & Vận hành BQT:** [Báo cáo bảo mật OWASP & chịu tải 50 CCU](docs/qa-reports/security-and-performance-report.md), [Hồ sơ nghiệm thu bàn giao v2.0.1](docs/qa-reports/system-acceptance-handover-report.md), [Triển khai Production Docker & TLS](docs/deployment/production-deployment-guide.md), [Cẩm nang sử dụng BQT](docs/user-guides/bluemoon-user-manual.md), [Giáo trình đào tạo BQT](docs/user-guides/bqt-training-curriculum.md)
