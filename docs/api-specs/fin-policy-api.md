# Đặc tả API Loại khoản thu & Chính sách Tính phí (FIN)

Phạm vi: `UC-FIN-001` (`FR-FIN-001`, `FR-FIN-012`) và `UC-FIN-002` (`WBS 3.2.2`, `FR-FIN-002`, `BR-FIN-001` .. `BR-FIN-005`, `BR-FIN-008`, `BR-FIN-009`).

---

## 1. Quy ước chung

| Thuộc tính | Quy định |
| :--- | :--- |
| Đường dẫn gốc | `http://localhost:8080/api/v1/fin` |
| Xác thực | `Authorization: Bearer <accessToken>` |
| Phân quyền `FeeType` (`UC-FIN-001`) | `ACCOUNTANT` thêm/sửa/ngừng sử dụng; `ADMIN` và `ACCOUNTANT` được tra cứu. |
| Phân quyền `FeePolicy` (`UC-FIN-002`) | `ADMIN` tạo mới và kết thúc hiệu lực; `ADMIN` và `ACCOUNTANT` được tra cứu; `RESIDENT_MANAGER` nhận `403 Forbidden`. |
| Kiểu tiền tệ | `DECIMAL(15,2)` (`BigDecimal`), tối đa 2 chữ số thập phân, không âm (`BR-FIN-001`). |
| Nhóm khoản thu (`FeeCategory`) | `SERVICE`, `MANAGEMENT`, `PARKING`, `DONATION`, `OTHER` |
| Phương thức tính (`CalculationMethod`) | `PER_AREA`, `FIXED_PER_HOUSEHOLD`, `PER_VEHICLE`, `MANUAL_AMOUNT` |
| Chu kỳ (`BillingCycle`) | `MONTHLY`, `ONE_TIME`, `PER_CAMPAIGN` |
| Loại không gian (`ApplicableUnitType`) | `APARTMENT`, `PENTHOUSE`, `KIOSK` hoặc `null` (áp dụng cho mọi loại không gian) |

Khi cơ sở dữ liệu trống ở lần khởi động đầu, `FinCatalogBootstrapRunner` tự tạo 4 loại khoản thu chuẩn (`SVC`, `MGMT`, `PRK`, `DONATE`); đơn giá không gán cứng mà do `ADMIN` cấu hình qua `FeePolicy` (`BR-FIN-003`).

---

## 2. Loại khoản thu (`/api/v1/fin/fee-types` – `UC-FIN-001`)

- `GET /api/v1/fin/fee-types?includeInactive=false&category=&keyword=`: Liệt kê danh mục loại khoản thu (`ADMIN`, `ACCOUNTANT`).
- `GET /api/v1/fin/fee-types/{id}`: Xem chi tiết loại khoản thu (`ADMIN`, `ACCOUNTANT`).
- `POST /api/v1/fin/fee-types` (`ACCOUNTANT`): Tạo loại khoản thu mới. Nếu `category = DONATION`, bắt buộc `mandatory = false`.
- `PUT /api/v1/fin/fee-types/{id}` (`ACCOUNTANT`): Cập nhật tên và mô tả.
- `PATCH /api/v1/fin/fee-types/{id}/deactivate` (`ACCOUNTANT`): Ngừng sử dụng loại khoản thu.

---

## 3. Chính sách tính phí (`/api/v1/fin/fee-policies` – `UC-FIN-002`)

### 3.1. Tạo chính sách tính phí mới

`POST /api/v1/fin/fee-policies` (`ADMIN`) -> `201 Created`

```json
{
  "feeTypeId": 2,
  "calculationMethod": "PER_AREA",
  "unitPrice": 7000.00,
  "billingCycle": "MONTHLY",
  "unitType": "APARTMENT",
  "effectiveFrom": "2026-01-01",
  "effectiveTo": null,
  "note": "Đơn giá phí quản lý căn hộ năm 2026"
}
```

Các quy tắc kiểm tra tại tầng nghiệp vụ:

1. `feeTypeId` phải tồn tại và đang hoạt động (`active = true`).
2. `unitPrice >= 0`, tối đa 2 chữ số thập phân (`BR-FIN-001`).
3. `effectiveTo` nếu truyền lên không được trước `effectiveFrom`.
4. Tương thích phương thức tính với nhóm khoản thu (`UC-FIN-002` bước 4.3):
   - `PER_VEHICLE` chỉ hợp lệ với nhóm `PARKING`.
   - Nhóm `PARKING` không nhận `PER_AREA`.
   - Nhóm `DONATION` không nhận `PER_AREA` hoặc `PER_VEHICLE`.
5. Chống chồng lấn hiệu lực (`BR-FIN-004`): Không cho phép hai chính sách của cùng `feeTypeId` có khoảng thời gian giao nhau trên cùng phạm vi `unitType` (chính sách có `unitType = null` phủ toàn bộ loại không gian nên giao với cả chính sách cụ thể lẫn `null`). Khi vi phạm, trả mã `409 Conflict` kèm ID và khoảng hiệu lực của chính sách đang xung đột.
6. Ghi nhận Audit Log `POLICY_CREATED` và trả thông báo nhắc giữ nguyên snapshot cho các nghĩa vụ thu đã phát sinh trước đó (`BR-FIN-005`).

### 3.2. Kết thúc hiệu lực chính sách

`PATCH /api/v1/fin/fee-policies/{id}/end` (`ADMIN`) -> `200 OK`

```json
{
  "effectiveTo": "2026-06-30",
  "note": "Kết thúc áp dụng đơn giá giai đoạn 1"
}
```

Đóng hiệu lực chính sách hiện hành mà không ghi đè bản ghi cũ, cho phép tạo phiên bản chính sách mới nối tiếp từ ngày kế tiếp và ghi Audit Log `POLICY_ENDED`.

### 3.3. Tra cứu và xem lịch sử chính sách

- `GET /api/v1/fin/fee-policies?feeTypeId=&unitType=&activeOnly=false&effectiveOn=&page=0&size=20` (`ADMIN`, `ACCOUNTANT`): Phân trang danh sách chính sách theo bộ lọc.
- `GET /api/v1/fin/fee-types/{feeTypeId}/policies` (`ADMIN`, `ACCOUNTANT`): Liệt kê toàn bộ lịch sử phiên bản chính sách của một loại khoản thu theo thứ tự `effectiveFrom` giảm dần.
- `GET /api/v1/fin/fee-policies/{id}` (`ADMIN`, `ACCOUNTANT`): Xem chi tiết một bản ghi chính sách.
