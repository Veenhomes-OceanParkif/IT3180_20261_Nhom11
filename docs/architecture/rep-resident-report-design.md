# Thiết kế Kỹ thuật Phân hệ Báo cáo Nhân khẩu Tháng (REP-003 & REP-004)

> **Phạm vi:** Thiết kế chi tiết chức năng **Báo cáo tổng hợp nhân khẩu & biến động tháng** (`UC-REP-003`) và tích hợp hai nguồn dữ liệu nhân khẩu vào cơ chế **Xuất báo cáo theo mẫu cấu hình** (`UC-REP-004`, `WBS 3.5.2`) trên Backend Spring Boot và Desktop Client JavaFX.

---

## 1. Ánh xạ Use Case & Thành phần Mã nguồn

| Use Case | Thành phần | Tầng | Vai trò |
| :--- | :--- | :--- | :--- |
| `UC-REP-003` | `ResidentReportController` | Backend API | Expose `GET /api/v1/rep/residents/monthly` (JSON) và `GET /api/v1/rep/residents/monthly/export` (Excel/PDF). |
| `UC-REP-003` | `ResidentReportService` | Backend Service | Tổng hợp KPI, phân loại nhân khẩu, sinh tệp Excel `.xlsx` (3 sheet) và PDF Unicode (`SimplePdfWriter`), ghi Audit Log. |
| `UC-REP-003` | `ResidentReportQueryPort` | Common SPI | Giao diện tách rời `rep` khỏi `hom` (được triển khai bởi `HomResidentReportQueryProvider`). |
| `UC-REP-004` | `ResidentMonthlyReportProvider` | Backend Export | Cung cấp dữ liệu bảng `RESIDENT_MONTHLY` cho `ReportExportService`, tự ẩn cột nhạy cảm theo mẫu. |
| `UC-REP-004` | `ResidentChangesReportProvider` | Backend Export | Cung cấp dữ liệu bảng `RESIDENT_CHANGES` cho `ReportExportService`, hỗ trợ mẫu `GENERAL` và `AUTHORITY`. |
| `UC-REP-003` | `ResidentReportView` | JavaFX Client | Màn hình chọn tháng, xem thẻ KPI, bảng nhân khẩu, bảng biến động và nút xuất Excel/PDF. |
| `UC-REP-004` | `ReportExportView` | JavaFX Client | Màn hình chọn loại báo cáo (`RESIDENT_MONTHLY`, `RESIDENT_CHANGES`), chọn mẫu biểu và tải tệp. |

---

## 2. Kiến trúc & Luồng Dữ liệu

Phân hệ `REP` tuân thủ tuyệt đối nguyên tắc Modular Monolith: **không import Repository hay Entity của `hom`**, chỉ gọi qua `ResidentReportQueryPort`.

```mermaid
sequenceDiagram
    actor User as ADMIN / RESIDENT_MANAGER
    participant UI as ResidentReportView / ReportExportView
    participant Ctrl as ResidentReportController / ReportExportController
    participant Svc as ResidentReportService
    participant Port as ResidentReportQueryPort (SPI)
    participant Out as Apache POI / SimplePdfWriter
    participant Audit as AuditEventPublisher

    User->>UI: Chọn tháng (vd: 2026-10) & định dạng
    UI->>Ctrl: GET /api/v1/rep/residents/monthly?month=2026-10
    Ctrl->>Svc: getMonthlyReport(2026-10, role)
    Svc->>Port: queryMonthlySnapshot(2026-10)
    Port-->>Svc: MonthlyResidencySnapshot (DTO bất biến)
    Svc-->>Ctrl: MonthlyResidentReportResponse
    Ctrl-->>UI: 200 OK (KPI + danh sách nhân khẩu + biến động)

    User->>UI: Nhấn Xuất Excel / Xuất PDF
    UI->>Ctrl: GET /api/v1/rep/residents/monthly/export?month=2026-10&format=PDF
    Ctrl->>Svc: exportMonthlyReport(2026-10, PDF, actor)
    Svc->>Port: queryMonthlySnapshot(2026-10)
    Svc->>Out: Sinh .xlsx (3 sheet) hoặc .pdf (DejaVuSans Unicode)
    Svc->>Audit: publish(RESIDENT_REPORT_EXPORTED)
    Ctrl-->>UI: 200 OK (byte[] + Content-Disposition)
```

---

## 3. Phân quyền & Chính sách Hiển thị Dữ liệu Nhạy cảm

| Endpoint / Chức năng | `ADMIN` | `RESIDENT_MANAGER` | `ACCOUNTANT` |
| :--- | :---: | :---: | :---: |
| `GET /api/v1/rep/residents/monthly` | Cho phép (CCCD đầy đủ) | Cho phép (CCCD đầy đủ) | **403 Forbidden** |
| `GET /api/v1/rep/residents/monthly/export` | Cho phép | Cho phép | **403 Forbidden** |
| `POST /api/v1/rep/export` (`RESIDENT_MONTHLY`, `RESIDENT_CHANGES`) | Cho phép | Cho phép | **403 Forbidden** |

### Phân biệt mẫu biểu (`ReportTemplateRegistry`)
- **Mẫu nội bộ (`GENERAL`):** `ResidentMonthlyReportProvider` và `ResidentChangesReportProvider` đánh dấu các cột định danh (`cccd`, `soDienThoai`, `queQuan`, ...) bằng thuộc tính `sensitive = true`. Khi chọn mẫu `GENERAL`, khung xuất báo cáo tự động **ẩn toàn bộ cột nhạy cảm** để an toàn khi lưu hành nội bộ.
- **Mẫu nộp cơ quan chức năng (`RESIDENT_AUTHORITY`, `RESIDENT_CHANGES_AUTHORITY`):** Giữ đầy đủ cột nhạy cảm (số CCCD đã giải mã, SĐT, quê quán, lý do biến động) và tiêu đề hành chính chuẩn phục vụ báo cáo Công an phường / cơ quan quản lý cư trú.

---

## 4. Định dạng Tệp Xuất (Excel & PDF)

### 4.1. Xuất Excel (`.xlsx` — Apache POI)
- **`UC-REP-003` (`exportMonthlyReport`):** Tệp gồm **3 sheet** rõ ràng:
  1. `TongHop`: Bảng chỉ số KPI (Tổng căn hộ hoạt động, Đang có hộ ở, Căn hộ trống, Tổng hộ, Hộ mới/kết thúc trong tháng, Tổng nhân khẩu, Thường trú, Tạm trú, Tạm vắng, Tổng biến động).
  2. `DanhSachNhanKhau`: Danh sách chi tiết nhân khẩu đang cư trú tại cuối kỳ báo cáo kèm mã căn hộ, mã hộ, vai trò chủ hộ, loại cư trú, CCCD.
  3. `BienDongThang`: Toàn bộ sự kiện biến động phát sinh trong khoảng `[01, ngày cuối tháng]`.

### 4.2. Xuất PDF (`.pdf` — `SimplePdfWriter`)
- Sử dụng `SimplePdfWriter` (thư viện dùng chung tại `com.bluemoon.common.util`) đã nhúng font **DejaVuSans** hỗ trợ đầy đủ tiếng Việt có dấu Unicode, xuất chuẩn header `%PDF-`, hỗ trợ tự động ngắt trang và căn bảng ngang (landscape) cho bảng nhiều cột.

---

## 5. Kiểm thử Tự động Phân hệ REP (Báo cáo Nhân khẩu)

| Lớp kiểm thử | Loại | Trọng tâm xác minh |
| :--- | :--- | :--- |
| `ResidentReportServiceTest` | Unit | Tính toán KPI, xử lý trạng thái không có dữ liệu, sinh byte[] Excel/PDF hợp lệ và phát sự kiện Audit Log. |
| `ResidentExportProvidersTest` | Unit | Kiểm tra `reportType`, `paramKeys`, phân quyền `allowedRoles` và cơ chế ẩn/hiện cột `sensitive` giữa mẫu `GENERAL` với `RESIDENT_AUTHORITY` / `RESIDENT_CHANGES_AUTHORITY`. |
| `ResidentReportIntegrationTest` | Integration | E2E MockMvc cho `UC-REP-003` & `UC-REP-004`: truy vấn JSON theo tháng, chặn `403` với `ACCOUNTANT`, xuất `.xlsx` đủ 3 sheet, xuất `.pdf` có header `%PDF-`, và xác nhận bản ghi Audit Log. |

> **Xem thêm:** Đặc tả chi tiết hợp đồng REST API tại [rep-resident-report-api.md](../api-specs/rep-resident-report-api.md) và bộ request mẫu chạy thử tại [rep-resident-report-requests.http](../api-specs/requests/rep-resident-report-requests.http).
