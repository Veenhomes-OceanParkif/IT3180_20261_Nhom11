# Thiết kế Kỹ thuật Phân hệ Căn hộ & Cư dân (HOM)

> **Phạm vi:** Các chức năng quản lý nhân khẩu, tạm trú/tạm vắng, tra cứu bảo mật CCCD, lịch sử biến động và cảnh báo hết hạn (`UC-HOM-005` → `UC-HOM-009`, `WBS 2.2.3`, `3.1.4`, `3.3`, `3.3.2`) cùng lớp SPI cung cấp dữ liệu cư trú cho phân hệ `REP`.

---

## 1. Ánh xạ Use Case & Thành phần Mã nguồn

| Sprint | WBS | Use Case | Nghiệp vụ chính | Thành phần mã nguồn |
| :--- | :--- | :--- | :--- | :--- |
| Sprint 1 | `2.2.3` | `UC-HOM-005` | Thêm, cập nhật, tách hộ / xóa mềm nhân khẩu | `ResidentController`, `ResidentService`, `NationalIdCryptoService` |
| Sprint 1 | `2.2.3` | `UC-HOM-006` | Đăng ký, gia hạn, chấm dứt tạm trú / tạm vắng | `TemporaryStayController`, `TemporaryStayService` |
| Sprint 2 | `3.1.4` | `UC-HOM-007` | Tra cứu nhân khẩu đa tiêu chí & che CCCD theo vai trò | `ResidentService`, `ResidentSpecification`, `ResidentResponse` |
| Sprint 2 | `3.3` | `UC-HOM-008` | Ghi nhận và tra cứu Nhật ký biến động nhân khẩu bất biến | `ResidentHistoryController`, `ResidentHistoryService` |
| Sprint 2 | `3.3.2` | `UC-HOM-009` | Quét định kỳ `07:00` và cảnh báo tạm trú / tạm vắng hết hạn | `TemporaryAlertController`, `TemporaryAlertService` |
| Sprint 3 | `3.5.2` | SPI (`REP-003`) | Cung cấp snapshot cư trú & tái dựng trạng thái kỳ lịch sử cho `REP` | `HomResidentReportQueryProvider` |

---

## 2. Kiến trúc Nội bộ Phân hệ HOM

```mermaid
flowchart TB
    subgraph API["REST Controllers (/api/v1/hom/**)"]
        RC["ResidentController"]
        TSC["TemporaryStayController"]
        RHC["ResidentHistoryController"]
        TAC["TemporaryAlertController"]
    end

    subgraph SVC["Domain Services"]
        RS["ResidentService"]
        TSS["TemporaryStayService"]
        RHS["ResidentHistoryService"]
        TAS["TemporaryAlertService (Cron 07:00)"]
        CRYPTO["NationalIdCryptoService"]
    end

    subgraph INT["Integration Providers (SPI)"]
        HRQP["HomResidentReportQueryProvider"]
    end

    subgraph DB["Flyway Schema V2 (9 bảng HOM)"]
        T1["units / unit_parties"]
        T2["households / household_head_assignments"]
        T3["residents / household_memberships"]
        T4["temporary_residences / temporary_absences"]
        T5["resident_histories (append-only)"]
    end

    RC --> RS --> CRYPTO & RHS & T3
    TSC --> TSS --> RHS & T4
    RHC --> RHS --> T5
    TAC --> TAS --> T4
    HRQP --> CRYPTO & T1 & T2 & T3 & T4 & T5
```

---

## 3. Cơ chế Bảo mật Số CCCD/CMND 3 Cột (`BR-HOM-010`, `NFR-SEC-005`)

Bảng `residents` không lưu plaintext số CCCD/CMND mà tách thành 3 cột để vừa bảo mật dữ liệu tĩnh, vừa kiểm tra trùng lặp chính xác và che số nhanh:

| Cột | Kiểu dữ liệu | Cơ chế xử lý |
| :--- | :--- | :--- |
| `national_id_encrypted` | `VARBINARY` / `BLOB` | Mã hóa đối xứng **AES-256-GCM** (IV ngẫu nhiên 12 byte, tag 128 bit). Chỉ giải mã khi vai trò là `ADMIN` hoặc `RESIDENT_MANAGER`. |
| `national_id_hash` | `VARCHAR(64) UNIQUE` | **HMAC-SHA256** trên giá trị chuẩn hóa (`trim().toUpperCase()`). Dùng cho `existsByNationalIdHash` chống trùng CCCD mà không lộ số gốc. |
| `national_id_last4` | `VARCHAR(4)` | Lưu 4 ký tự cuối; phương thức static `NationalIdCryptoService.mask(last4)` trả về `****1234` cho vai trò `ACCOUNTANT` (hoặc `****` nếu dưới 4 ký tự). |

---

## 4. Các Quy tắc Nghiệp vụ Trọng yếu

- **`BR-HOM-007` (Chủ hộ duy nhất đang hoạt động):** Mỗi hộ `ACTIVE` luôn có đúng 1 bản ghi `HouseholdHeadAssignment` hiệu lực (`toDate == null`). Không cho phép tách chủ hộ khi chưa thực hiện `UC-HOM-004` (đổi chủ hộ).
- **`BR-HOM-008` (Cư trú duy nhất trên mỗi nhân khẩu):** Một nhân khẩu không thể đồng thời có 2 `HouseholdMembership` đang hoạt động ở 2 hộ khác nhau.
- **`BR-HOM-009` (Thời hạn tạm trú / tạm vắng ≥ 30 ngày):** Kiểm tra `ChronoUnit.DAYS.between(startDate, endDate) >= 30`, `endDate > startDate`, và không chồng lấn khoảng thời gian với hồ sơ tạm trú/tạm vắng đang hiệu lực.
- **`BR-HOM-011` (Tính bất biến của Lịch sử biến động):** Bảng `resident_histories` chỉ cho phép thêm mới (append-only), lưu `event_type`, `occurred_on`, `recorded_by`, `household_id`, `resident_id` và chi tiết `payload_json` (tuần tự hóa bằng Jackson `ObjectMapper`).
- **`BR-HOM-012` (Cảnh báo hết hạn tạm trú / tạm vắng):** `TemporaryAlertService` phân loại 2 mức `OVERDUE` (`daysRemaining < 0`) và `UPCOMING` (`0 <= daysRemaining <= thresholdDays`, mặc định `14` ngày, tối đa `90` ngày). Sắp xếp ưu tiên `OVERDUE` lên đầu, tiếp theo tăng dần theo `daysRemaining` và `unitCode`.
- **`BR-HOM-013` (Bảo toàn lịch sử khi rời hộ):** Tách nhân khẩu chỉ đóng `HouseholdMembership` (`leftOn = effectiveDate`, `status = LEFT`), giữ nguyên hồ sơ `Resident` và lịch sử cư trú.

---

## 5. Tác vụ Quét Định kỳ & Lớp SPI Tái dựng Kỳ Lịch sử

### 5.1. Scheduler `TemporaryAlertService.runDailyExpiryScan()`
- Cấu hình `@Scheduled(cron = "${bluemoon.hom.alert.cron:0 0 7 * * *}")` chạy lúc `07:00` hằng ngày.
- Được bọc `try/catch` fault-tolerant: nếu xảy ra lỗi DB tạm thời, ghi log `ERROR` và để lượt chạy kế tiếp xử lý bù mà không làm chết luồng Scheduler.

### 5.2. SPI `HomResidentReportQueryProvider` (triển khai `ResidentReportQueryPort`)
Cung cấp dữ liệu thuần DTO (`MonthlyResidencySnapshot`) cho phân hệ `REP` mà không làm lộ Entity `hom`:
1. **Lọc hộ hoạt động trong tháng báo cáo `[firstDay, lastDay]`:** giữ hộ có `startedOn <= lastDay` và (`endedOn == null || endedOn >= firstDay`), loại bỏ hộ tạo ở tháng tương lai.
2. **Lọc nhân khẩu hoạt động trong kỳ:** giữ membership có `joinedOn <= lastDay` và (`leftOn == null || leftOn >= firstDay`).
3. **Tái dựng trạng thái cư trú lịch sử tại `lastDay`:** đối chiếu `temporary_residences` và `temporary_absences` giao cắt với ngày cuối tháng để khôi phục chính xác `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE` / `PERMANENT_RESIDENCE` kể cả khi hồ sơ hiện tại đã kết thúc sau kỳ báo cáo.
4. **Giải mã & che CCCD:** cung cấp đồng thời `fullNationalId` (AES-GCM decrypt) và `maskedNationalId` (`****XXXX`) để tầng `REP` chọn theo vai trò và mẫu biểu.

---

## 6. Kiểm thử Tự động Phân hệ HOM

| Lớp kiểm thử | Loại | Trọng tâm xác minh |
| :--- | :--- | :--- |
| `NationalIdCryptoServiceTest` | Unit | AES-GCM encrypt/decrypt, HMAC-SHA256 hash nhất quán, `mask` 4 số cuối. |
| `ResidentAndTempServiceTest` | Unit | Nghiệp vụ thêm/sửa/tách nhân khẩu (`UC-HOM-005`) và tạm trú/tạm vắng ≥ 30 ngày (`UC-HOM-006`). |
| `HistoryAndAlertServiceTest` | Unit | Validation, lỗi 404, JSON payload của `ResidentHistoryService` (`UC-HOM-008`); sắp xếp `OVERDUE` trước và fault-tolerance của `TemporaryAlertService` (`UC-HOM-009`). |
| `HomResidentReportQueryProviderTest` | Unit | Tái dựng snapshot tháng lịch sử `2026-10`, loại hộ tương lai, khôi phục trạng thái `TEMPORARY_RESIDENCE`, giải mã/che CCCD và thu thập `resident_histories`. |
| `HomControllerIntegrationTest` | Integration | E2E MockMvc + H2/Flyway cho toàn bộ `UC-HOM-001` → `UC-HOM-009` và kiểm tra che CCCD cho `ACCOUNTANT`. |
