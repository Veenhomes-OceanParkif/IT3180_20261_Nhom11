# Đặc tả API Báo cáo Tổng hợp Nhân khẩu & Biến động theo Tháng (REP / HOM)

Phạm vi: `UC-REP-003`, `UC-REP-004`, `UC-HOM-008 LC2` (`WBS 3.5.2`, `FR-REP-003`, `FR-REP-004`, `BR-REP-001` .. `BR-REP-003`).

---

## 1. Quy ước kiến trúc & Phân quyền

| Thuộc tính | Quy định |
| :--- | :--- |
| Đường dẫn gốc | `/api/v1/rep/resident-reports` |
| Xác thực | `Authorization: Bearer <accessToken>` |
| Vai trò được phép | `RESIDENT_MANAGER`, `ADMIN` (`ACCOUNTANT` nhận `403 Forbidden`) |
| Nguyên tắc truy vấn | Chỉ đọc dữ liệu cư trú qua cổng `ResidentReportQueryProvider` (`HomResidentReportQueryProvider` thuộc `HOM`), không truy cập bảng chéo (`BR-REP-001`). |
| Ngưỡng phản hồi mục tiêu | Dưới 5 giây (`BR-REP-003`, `NFR-PERF-003`); tự ghi cảnh báo hiệu năng nếu vượt ngưỡng. |
| Kiểm toán xuất dữ liệu | Mọi lần gọi `/export` ghi bản ghi `REP_RESIDENT_REPORT_EXPORTED` (`targetType = REPORT`) vào `audit_logs` (`BR-REP-002`). |

---

## 2. Tổng hợp báo cáo trên giao diện (`UC-REP-003`)

- **Endpoint:** `GET /api/v1/rep/resident-reports`
- **Tham số truy vấn:**
  - `period` *(bắt buộc nếu không truyền cặp `year` + `month`)*: Hỗ trợ cả chuẩn `MM/YYYY` (ví dụ `11/2026`) và `YYYY-MM` (ví dụ `2026-11`). Không được vượt quá tháng hiện tại (`400 Bad Request`).
  - `reportType` *(tùy chọn, mặc định `FULL_SUMMARY`)*:
    - `FULL_SUMMARY`: Tổng hợp đầy đủ hộ, nhân khẩu, cơ cấu giới tính/độ tuổi, loại cư trú và danh sách biến động tháng.
    - `DEMOGRAPHICS_ONLY`: Chỉ lấy chỉ tiêu cơ cấu nhân khẩu và danh sách nhân khẩu.
    - `CHANGES_ONLY`: Chỉ lấy tổng hợp và danh sách sự kiện biến động trong tháng.
    - `TEMPORARY_RESIDENCY`: Chỉ lọc danh sách nhân khẩu đang tạm trú hoặc tạm vắng trong kỳ kèm biến động.
  - `childMaxAge`, `workingMinAge`, `workingMaxAge` *(tùy chọn — `UC-REP-003 LC1`)*: Ghi đè ngưỡng phân nhóm tuổi (mặc định cấu hình tại `application.yml`: Trẻ em `<= 15`, Độ tuổi lao động `16..60`, Trên tuổi lao động `> 60`). Yêu cầu `0 <= childMaxAge < workingMinAge <= workingMaxAge`.

### Cấu trúc phản hồi mẫu

```json
{
  "success": true,
  "message": "Tổng hợp báo cáo nhân khẩu thành công",
  "data": {
    "reportType": "FULL_SUMMARY",
    "reportTypeLabel": "Tổng hợp nhân khẩu và biến động tháng",
    "period": "2026-11",
    "periodDisplay": "11/2026",
    "periodStart": "2026-11-01",
    "periodEnd": "2026-11-30",
    "referenceDate": "2026-11-30",
    "dataAvailable": true,
    "empty": false,
    "ageThresholds": {
      "childMaxAge": 15,
      "workingMinAge": 16,
      "workingMaxAge": 60
    },
    "totalActiveUnits": 250,
    "occupiedUnits": 210,
    "vacantUnits": 40,
    "totalActiveHouseholds": 210,
    "newHouseholdsInMonth": 2,
    "endedHouseholdsInMonth": 1,
    "totalResidents": 720,
    "maleCount": 350,
    "femaleCount": 370,
    "otherGenderCount": 0,
    "childrenCount": 145,
    "workingAgeCount": 495,
    "seniorCount": 80,
    "permanentResidenceCount": 668,
    "temporaryResidenceCount": 40,
    "temporaryAbsenceCount": 12,
    "changeSummary": {
      "totalEvents": 8,
      "movedInCount": 5,
      "movedOutCount": 3,
      "deceasedCount": 0,
      "transferredCount": 0,
      "headChangedCount": 0,
      "temporaryResidenceCount": 0,
      "temporaryAbsenceCount": 0,
      "profileUpdatedCount": 0,
      "summaryText": "5 chuyển đến, 3 chuyển đi"
    },
    "residents": [],
    "monthlyChanges": []
  }
}
```

---

## 3. Xuất báo cáo theo biểu mẫu Excel / PDF (`UC-REP-004`)

- **Endpoint:** `GET /api/v1/rep/resident-reports/export`
- **Tham số bổ sung:**
  - `template` *(mặc định `GENERAL`)*:
    - `GENERAL` (**Mẫu chung nội bộ BQT**): Che dữ liệu nhạy cảm không thuộc mẫu chung — chỉ hiển thị năm sinh và số CCCD che dạng `****1234` (`UC-REP-004 LC1`).
    - `AUTHORITY` (hoặc `AUTHORITY_CT01` — **Biểu mẫu cơ quan chức năng**): Hiển thị đầy đủ ngày sinh `dd/MM/yyyy`, số CCCD/CMND giải mã, quê quán, quan hệ với chủ hộ và loại cư trú (`FR-REP-004`).
    - Nếu truyền mã biểu mẫu chưa cấu hình: Hệ thống không báo lỗi mà tự động chuyển về `GENERAL`, trả kèm header `X-Report-Template-Applied: GENERAL` và `X-Report-Template-Fallback: true` (`UC-REP-004` bước 3.1).
  - `format` *(mặc định `XLSX`)*: `XLSX` (tệp Excel `.xlsx`) hoặc `PDF` (tệp `.pdf` khổ A4 ngang).
