# Thiết kế Kỹ thuật Phân hệ HOM (Nhân khẩu – Tạm trú/Tạm vắng – Lịch sử & Cảnh báo) và Báo cáo Nhân khẩu Tháng (REP-003 / REP-004)

> **Phạm vi tài liệu:** Tài liệu tổng hợp thiết kế kiến trúc, mô hình dữ liệu, quy tắc nghiệp vụ, luồng bảo mật và chiến lược kiểm thử cho toàn bộ hạng mục do **Hoàng Đức Doanh** phụ trách xuyên suốt Sprint 1–3 (`WBS 2.2.3`, `3.1.4`, `3.3`, `3.3.2`, `3.5.2`) trên hệ thống Quản lý Chung cư BlueMoon.

---

## 1. Tổng quan Phạm vi & Ánh xạ WBS / SRS

| Sprint | WBS | Use Case | Nghiệp vụ cốt lõi | Thành phần chính |
| :--- | :--- | :--- | :--- | :--- |
| **Sprint 1** | `2.2.3` | `UC-HOM-005` | Thêm, cập nhật, xóa mềm / tách hộ nhân khẩu | `ResidentService`, `ResidentController`, `NationalIdCryptoService` |
| **Sprint 1** | `2.2.3` | `UC-HOM-006` | Ghi nhận, gia hạn, chấm dứt tạm trú / tạm vắng | `TemporaryStayService`, `TemporaryStayController` |
| **Sprint 2** | `3.1.4` | `UC-HOM-007` | Tra cứu nhân khẩu đa tiêu chí, che số CCCD theo vai trò (`MASK_NATIONAL_ID`) | `ResidentService`, `ResidentSpecification`, `ResidentResponse` |
| **Sprint 2** | `3.3` | `UC-HOM-008` | Nhật ký biến động nhân khẩu bất biến theo hộ / nhân khẩu / loại sự kiện | `ResidentHistoryService`, `ResidentHistoryController` |
| **Sprint 2** | `3.3.2` | `UC-HOM-009` | Quét định kỳ 07:00 & cảnh báo tạm trú / tạm vắng sắp hết hạn / quá hạn | `TemporaryAlertService`, `TemporaryAlertController` |
| **Sprint 3** | `3.5.2` | `UC-REP-003` | Báo cáo tổng hợp nhân khẩu & biến động tháng (hỗ trợ tái dựng kỳ lịch sử), xuất Excel/PDF | `HomResidentReportQueryProvider`, `ResidentReportService`, `ResidentReportController`, `ResidentReportView` |
| **Sprint 3** | `3.5.2` | `UC-REP-004` | Tích hợp mẫu báo cáo nhân khẩu & biến động vào cơ chế xuất theo mẫu cấu hình (`ReportTemplateRegistry`) | `ResidentMonthlyReportProvider`, `ResidentChangesReportProvider`, `ReportExportController` |

---

## 2. Kiến trúc Modular Monolith & Ranh giới Phân hệ

Hệ thống tuân thủ kiến trúc **Modular Monolith** (xem [docs/AAS_Integration_Guide.md](../AAS_Integration_Guide.md)): các phân hệ nghiệp vụ **không truy cập chéo Repository hoặc Entity** của nhau mà giao tiếp qua SPI/Port trong `com.bluemoon.common.integration`.

```mermaid
flowchart LR
    subgraph Client["JavaFX Desktop Client"]
        RV["ResidentView / HouseholdView"]
        RRV["ResidentReportView (UC-REP-003)"]
        REV["ReportExportView (UC-REP-004)"]
    end

    subgraph REP["Module REP (Báo cáo & Xuất biểu mẫu)"]
        RRC["ResidentReportController"]
        RRS["ResidentReportService"]
        REC["ReportExportController"]
        RES["ReportExportService"]
        RMP["ResidentMonthlyReportProvider"]
        RCP["ResidentChangesReportProvider"]
        RTR["ReportTemplateRegistry"]
    end

    subgraph COMMON["Module common.integration (SPI Contract)"]
        SPI["ResidentReportQueryPort"]
        AUDIT["AuditEventPublisher"]
        PDF["SimplePdfWriter (DejaVuSans)"]
    end

    subgraph HOM["Module HOM (Căn hộ & Cư dân)"]
        HRQP["HomResidentReportQueryProvider"]
        RS["ResidentService"]
        TSS["TemporaryStayService"]
        RHS["ResidentHistoryService"]
        TAS["TemporaryAlertService (Cron 07:00)"]
        CRYPTO["NationalIdCryptoService (AES-GCM + HMAC)"]
    end

    RV --> RS & TSS & RHS & TAS
    RRV --> RRC --> RRS --> SPI
    REV --> REC --> RES --> RMP & RCP
    RMP & RCP --> RRS
    RES --> RTR & PDF
    RRS --> PDF & AUDIT
    SPI -. implements .-> HRQP
    HRQP --> CRYPTO
    RS --> CRYPTO & RHS & AUDIT
    TSS --> RHS & AUDIT
```

### Nguyên tắc tách biệt bắt buộc
1. **Không rò rỉ Entity `hom` sang `rep`**: `HomResidentReportQueryProvider` chuyển đổi toàn bộ bản ghi từ `UnitRepository`, `HouseholdRepository`, `HouseholdMemberRepository`, `TemporaryResidenceRepository`, `TemporaryAbsenceRepository`, `ResidentHistoryRepository` thành các DTO bất biến (`HouseholdSnapshot`, `ResidentSnapshot`, `ChangeEventSnapshot`) định nghĩa tại `ResidentReportQueryPort`.
2. **Bảo vệ dữ liệu nhạy cảm ngay tại tầng Provider**: `ResidentReportService` nhận cờ `unmaskedSensitive` (chỉ `ADMIN` và `RESIDENT_MANAGER` được giải mã; `ACCOUNTANT` bị chặn 403 trên API `UC-REP-003` và nhận bản che `****XXXX` ở mẫu `GENERAL`).
3. **Audit Log thống nhất**: Mọi thao tác thay đổi dữ liệu nhân khẩu, tạm trú/tạm vắng và hành động xuất báo cáo (`RESIDENT_REPORT_EXPORTED`, `REPORT_TEMPLATE_EXPORTED`) đều phát sự kiện qua `AuditEventPublisher`.

---

## 3. Thiết kế Dữ liệu & Các Ràng buộc Cốt lõi

Schema HOM được quản lý bằng Flyway (`V2__init_hom_schema.sql`, `V4__...`) gồm 9 bảng chính: `units`, `unit_parties`, `households`, `residents`, `household_members`, `temporary_residences`, `temporary_absences`, `resident_histories`, `temporary_expiry_alerts`.

### 3.1. Cơ chế bảo mật số CCCD/CMND 3 cột (`BR-HOM-010`, `NFR-SEC-005`)

Để vừa bảo mật số giấy tờ định danh khi lưu trữ (encryption-at-rest), vừa hỗ trợ kiểm tra trùng lặp chính xác (O(1) bằng unique index) và hiển thị che nhanh không cần giải mã:

| Cột trong `residents` | Kiểu dữ liệu | Thuật toán / Vai trò |
| :--- | :--- | :--- |
| `national_id_encrypted` | `VARCHAR(512)` | Mã hóa đối xứng **AES-256-GCM** (kèm IV ngẫu nhiên 12 byte, tag 128 bit, mã hóa Base64). Chỉ giải mã khi người dùng có quyền `ADMIN` / `RESIDENT_MANAGER`. |
| `national_id_hash` | `VARCHAR(64) UNIQUE` | **HMAC-SHA256** (dùng secret key cấu hình) trên chuỗi chuẩn hóa đã trim/uppercase. Phục vụ `existsByNationalIdHash` chống trùng CCCD mà không lộ plaintext. |
| `national_id_last4` | `VARCHAR(4)` | 4 ký tự cuối để tạo chuỗi che dạng `****1234` (nếu số giấy tờ ngắn hơn 4 ký tự thì trả `****`). |

### 3.2. Các Business Rule trọng yếu đã hiện thực hóa

- **`BR-HOM-007` (Chủ hộ duy nhất đang hoạt động):** Mỗi hộ đang `ACTIVE` luôn có đúng 1 `HouseholdMember` có `is_head = true` và `active = true`. Không thể tách hoặc xóa chủ hộ nếu chưa chuyển quyền chủ hộ (`UC-HOM-004`).
- **`BR-HOM-008` (Cư trú duy nhất trên mỗi nhân khẩu):** Một nhân khẩu không thể đồng thời có 2 bản ghi `HouseholdMember` đang `active = true` ở 2 hộ khác nhau.
- **`BR-HOM-009` (Thời hạn tạm trú / tạm vắng tối thiểu 30 ngày):** Khi đăng ký `TemporaryResidence` hoặc `TemporaryAbsence`, hệ thống kiểm tra `ChronoUnit.DAYS.between(fromDate, toDate) >= 30` và `toDate > fromDate`; không cho phép trùng khoảng thời gian chồng lấn với hồ sơ đang hiệu lực (`ACTIVE` / `EXTENDED`).
- **`BR-HOM-011` (Tính bất biến của Lịch sử biến động):** `resident_histories` là bảng append-only (không có API sửa/xóa). Mỗi biến động lưu kèm `payload_json` (JSON serialized qua Jackson `ObjectMapper`), `event_type`, `occurred_at`, `performed_by`, `household_id`, `resident_id`.
- **`BR-HOM-012` (Cảnh báo hết hạn tạm trú / tạm vắng):** Hỗ trợ hai mức ưu tiên `OVERDUE` (`daysRemaining < 0`) và `UPCOMING` (`0 <= daysRemaining <= thresholdDays`, mặc định `14` ngày, tối đa `90` ngày).
- **`BR-HOM-013` (Chống mất dữ liệu lịch sử khi tách hộ):** Xóa nhân khẩu khỏi hộ thực hiện đóng `HouseholdMember` (`active = false`, `leftOn = effectiveDate`) thay vì xóa cứng bản ghi `Resident`.

---

## 4. Luồng Tác vụ Định kỳ & Tái dựng Báo cáo Lịch sử

### 4.1. Quét cảnh báo hết hạn tự động (`TemporaryAlertService` – `UC-HOM-009`)
- Lịch chạy mặc định: `@Scheduled(cron = "${bluemoon.hom.alert.cron:0 0 7 * * *}")` (07:00 mỗi ngày).
- Cơ chế **fault-tolerant**: Lỗi trong quá trình quét được bắt (`try/catch`), ghi log cảnh báo mà không làm sập Scheduler thread.
- Sắp xếp kết quả cảnh báo theo thứ tự ưu tiên: **Quá hạn (`OVERDUE`) trước**, sau đó tăng dần theo số ngày còn lại (`daysRemaining`), rồi theo mã căn hộ (`unitCode`).

### 4.2. Luồng lập Báo cáo Nhân khẩu & Biến động Tháng (`UC-REP-003`)

```mermaid
sequenceDiagram
    actor User as ADMIN / RESIDENT_MANAGER
    participant Ctrl as ResidentReportController
    participant Svc as ResidentReportService
    participant Port as HomResidentReportQueryProvider
    participant PDF as SimplePdfWriter / Apache POI

    User->>Ctrl: GET /api/v1/rep/residents/monthly?month=2026-10
    Ctrl->>Svc: getMonthlyReport(YearMonth.of(2026, 10), role)
    Svc->>Port: loadMonthlySnapshot(2026-10, unmaskedSensitive=true)
    Note over Port: 1. Lọc hộ có startedOn <= 2026-10-31<br/>   và (endedOn == null || endedOn >= 2026-10-01)<br/>2. Lọc nhân khẩu có joinedOn <= 2026-10-31<br/>   và (leftOn == null || leftOn >= 2026-10-01)<br/>3. Tái dựng residenceType theo kỳ tạm trú/tạm vắng<br/>   giao cắt với cuối kỳ (2026-10-31)<br/>4. Truy vấn resident_histories trong [01/10, 31/10]
    Port-->>Svc: MonthlyResidentDataset
    Svc-->>Ctrl: MonthlyResidentReportResponse
    Ctrl-->>User: 200 OK (JSON tổng hợp + chi tiết hộ/nhân khẩu/biến động)

    User->>Ctrl: GET /api/v1/rep/residents/monthly/export?month=2026-10&format=PDF
    Ctrl->>Svc: exportMonthlyReport(2026-10, PDF, role)
    Svc->>PDF: Sinh tệp PDF Unicode (DejaVuSans) / Excel .xlsx (3 sheet)
    Svc-->>Ctrl: byte[] + Content-Disposition
    Ctrl-->>User: 200 OK (application/pdf hoặc xlsx)
```

### 4.3. Hai Provider mở rộng cho Xuất theo Mẫu (`UC-REP-004`)

| Provider | Mã danh mục (`reportType`) | Quyền truy cập | Ứng xử với cột nhạy cảm (`sensitive = true`) |
| :--- | :--- | :--- | :--- |
| `ResidentMonthlyReportProvider` | `RESIDENT_MONTHLY` | `ADMIN`, `RESIDENT_MANAGER` | Mẫu `RESIDENT_AUTHORITY` giữ đầy đủ CCCD, SĐT, quê quán; mẫu `GENERAL` tự động ẩn toàn bộ cột `sensitive = true`. |
| `ResidentChangesReportProvider` | `RESIDENT_CHANGES` | `ADMIN`, `RESIDENT_MANAGER` | Xuất danh sách biến động phát sinh trong tháng theo thứ tự thời gian; mẫu `RESIDENT_CHANGES_AUTHORITY` kèm cột ghi chú/lý do chi tiết. |

---

## 5. Chiến lược & Ma trận Kiểm thử Tự động

Toàn bộ nghiệp vụ thuộc phạm vi HOM & REP-003/004 được phủ bằng cả **Unit Test** (Mockito thuần, tốc độ mili-giây) và **Integration Test** (Spring Boot Test + MockMvc + H2 + Flyway):

| Lớp kiểm thử | Loại | Phạm vi xác minh chính |
| :--- | :--- | :--- |
| `NationalIdCryptoServiceTest` | Unit | Mã hóa/giải mã AES-GCM, tính nhất quán HMAC-SHA256, che 4 số cuối (`maskLast4`). |
| `HistoryAndAlertServiceTest` | Unit | Validation tham số, lỗi 404, tuần tự hóa `payloadJson` (`UC-HOM-008`); sắp xếp cảnh báo `OVERDUE` trước, xử lý lỗi an toàn trong `runDailyExpiryScan` (`UC-HOM-009`). |
| `HomResidentReportQueryProviderTest` | Unit | Tái dựng trạng thái hộ/nhân khẩu ở tháng quá khứ (loại hộ tạo tương lai, giữ hộ đã kết thúc sau kỳ báo cáo, khôi phục trạng thái `TEMPORARY_RESIDENCE` lịch sử), giải mã/che CCCD theo quyền. |
| `ResidentExportProvidersTest` | Unit | Khai báo `reportType`, `paramKeys`, phân quyền `allowedRoles`, và lọc cột nhạy cảm giữa mẫu `GENERAL` với mẫu `AUTHORITY` (`UC-REP-004`). |
| `HomControllerIntegrationTest` | Integration | Luồng E2E `UC-HOM-001` đến `UC-HOM-009`: CRUD căn hộ, hộ, chủ hộ, nhân khẩu, tạm trú/tạm vắng, che CCCD cho `ACCOUNTANT`, nhật ký biến động và cảnh báo hết hạn. |
| `ResidentReportIntegrationTest` | Integration | Luồng E2E `UC-REP-003` & `UC-REP-004`: truy vấn JSON theo tháng, phân quyền 403 cho `ACCOUNTANT`, xuất Excel `.xlsx` (đủ 3 sheet) và PDF (`%PDF-`), xuất theo mẫu `RESIDENT_AUTHORITY` / `GENERAL` và kiểm tra Audit Log. |
