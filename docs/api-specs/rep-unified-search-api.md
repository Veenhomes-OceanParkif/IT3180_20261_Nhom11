# Đặc tả API Tra cứu Tổng hợp Nhiều phân hệ (REP)

Phạm vi: `UC-REP-002` (`WBS 3.5.1`, `FR-REP-002`, `BR-REP-001`, `BR-REP-003`, `BR-PRM-001`).

---

## 1. Quy ước kiến trúc & Phân quyền

| Thuộc tính | Quy định |
| :--- | :--- |
| Đường dẫn | `GET /api/v1/rep/unified-search?query=<mã_căn_hộ_hoặc_CCCD>` |
| Xác thực | `Authorization: Bearer <accessToken>` |
| Vai trò được phép | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` |
| Nguyên tắc truy vấn | Chỉ đọc qua các Query Provider trong `com.bluemoon.common.integration` (`ResidencySummaryQueryProvider`, `FinanceSummaryQueryProvider`, `ParkingSummaryQueryProvider`), không truy cập bảng chéo (`BR-REP-001`). |
| Ngưỡng phản hồi mục tiêu | Dưới 2 giây (`BR-REP-003`); tự ghi nhật ký cảnh báo hiệu năng nếu vượt ngưỡng. |

### Ma trận phạm vi hiển thị theo vai trò (`UC-REP-002` LC1 & bước 4.2)

| Vai trò | Khối Cư trú (`RESIDENCY`) | Khối Công nợ (`FINANCE`) | Khối Phương tiện (`PARKING`) |
| :--- | :--- | :--- | :--- |
| `ADMIN` | Hiển thị (CCCD đầy đủ) | Hiển thị | Hiển thị |
| `RESIDENT_MANAGER` | Hiển thị (CCCD đầy đủ) | **Ẩn** (`null`) | Hiển thị |
| `ACCOUNTANT` | Hiển thị (**che CCCD `****1234`**) | Hiển thị | **Ẩn** (`null`) |

---

## 2. Điều kiện đầu vào & Xử lý lỗi từng phần

1. Tham số `query` bắt buộc:
   - Nếu chỉ gồm chữ số: phải có đúng **9 chữ số** (CMND) hoặc **12 chữ số** (CCCD); sai độ dài trả `400 Bad Request`.
   - Nếu không phải chuỗi thuần chữ số: chuyển thành chữ in hoa và đối chiếu biểu thức `app.hom.unit-code-regex` (mặc định `^[A-Z]\d{3,4}$`); sai định dạng trả `400 Bad Request`.
2. Không tìm thấy bản ghi khớp: trả `200 OK` với `data.found = false`.
3. Chịu lỗi từng phần (`UC-REP-002` bước 4.1): Nếu `FIN` hoặc `PRK` chưa kết nối hoặc gặp sự cố thời gian chạy, API vẫn trả `200 OK` với dữ liệu cư trú từ `HOM`, đánh dấu `dataAvailable = false` trên khối tương ứng và tổng hợp thông báo vào mảng `warnings`.

---

## 3. Cấu trúc phản hồi mẫu (`ADMIN`)

```json
{
  "success": true,
  "message": "Tra cứu tổng hợp thành công",
  "data": {
    "query": "A1205",
    "queryType": "UNIT_CODE",
    "found": true,
    "includedSections": ["RESIDENCY", "FINANCE", "PARKING"],
    "residency": {
      "unitId": 1,
      "unitCode": "A1205",
      "unitType": "APARTMENT",
      "floorNumber": 12,
      "areaM2": 85.50,
      "unitActive": true,
      "occupancyStatus": "Đang ở",
      "householdId": 1,
      "householdCode": "HH-A1205-02",
      "householdStatus": "ACTIVE",
      "householdStartedOn": "2025-03-01",
      "headResidentId": 1,
      "headFullName": "Trần Thị C",
      "activeMemberCount": 2,
      "members": [
        {
          "residentId": 1,
          "fullName": "Trần Thị C",
          "relationshipToHead": "Chủ hộ",
          "residenceType": "PERMANENT_RESIDENCE",
          "lifecycleStatus": "ACTIVE",
          "nationalId": "001088001234",
          "head": true
        }
      ]
    },
    "finance": {
      "dataAvailable": false,
      "totalAmountDue": 0,
      "totalAmountPaid": 0,
      "totalOutstandingDebt": 0,
      "items": [],
      "warning": "Dữ liệu công nợ chi tiết từ phân hệ Thu phí (FIN) chưa được kết nối"
    },
    "parking": {
      "dataAvailable": false,
      "activeVehicleCount": 0,
      "vehicles": [],
      "warning": "Dữ liệu phương tiện từ phân hệ Bãi xe (PRK) chưa được kết nối"
    },
    "warnings": [
      "Dữ liệu công nợ chi tiết từ phân hệ Thu phí (FIN) chưa được kết nối",
      "Dữ liệu phương tiện từ phân hệ Bãi xe (PRK) chưa được kết nối"
    ]
  }
}
```

---

## 4. Hướng dẫn kết nối cho phân hệ `FIN` và `PRK` khi hợp nhất

- **Phân hệ `FIN`**: Tạo một `@Service` triển khai `com.bluemoon.common.integration.FinanceSummaryQueryProvider` trả `dataAvailable = true` kèm danh sách `DebtLineItem` của hộ gia đình. Spring sẽ tự động thay thế `DefaultFinanceSummaryQueryProvider`.
- **Phân hệ `PRK`**: Tạo một `@Service` triển khai `com.bluemoon.common.integration.ParkingSummaryQueryProvider` trả `dataAvailable = true` kèm danh sách `VehicleItem` thuộc `unitId`. Spring sẽ tự động thay thế `DefaultParkingSummaryQueryProvider`.
