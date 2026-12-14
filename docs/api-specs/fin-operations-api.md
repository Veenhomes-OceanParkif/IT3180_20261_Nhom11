# Đặc tả API – Nghiệp vụ Thu phí & Công nợ (FIN – Sprint 2)

Phạm vi: `UC-FIN-003` (Kỳ thu / Đợt đóng góp), `UC-FIN-004` (Sinh nghĩa vụ thu kèm Snapshot), `UC-FIN-005` (Ghi nhận thanh toán), `UC-FIN-006` (Hủy giao dịch `VOIDED`), `UC-FIN-007` (Tra cứu công nợ & lịch sử thu), `UC-FIN-008` (Lập bảng kê / thông báo thu phí, xuất PDF/Excel).
*(Đối với `UC-FIN-001` & `UC-FIN-002`, xem [fin-policy-api.md](fin-policy-api.md).)*

## 1. Phân quyền (RBAC – BR-FIN-009)
- **`ACCOUNTANT`**: Tạo/mở/đóng kỳ thu; xem trước, sinh, hủy/sinh lại nghĩa vụ thu; ghi nhận thanh toán và hủy giao dịch (`VOIDED`); tra cứu công nợ & lịch sử thu.
- **`ADMIN`**: Quyền chỉ đọc toàn bộ kỳ thu, nghĩa vụ thu, lịch sử thanh toán và công nợ.
- **`RESIDENT_MANAGER`**: Không có quyền truy cập (`403 Forbidden`).

---

## 2. Kỳ thu / Đợt đóng góp (`UC-FIN-003`)

| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/fin/collection-periods` | `ADMIN`, `ACCOUNTANT` | Tra cứu danh sách kỳ thu (`feeTypeId`, `status`, `keyword`, `page`, `size`) |
| `GET` | `/api/v1/fin/collection-periods/{id}` | `ADMIN`, `ACCOUNTANT` | Chi tiết kỳ thu |
| `POST` | `/api/v1/fin/collection-periods` | `ACCOUNTANT` | Tạo kỳ thu định kỳ hoặc đợt đóng góp tự nguyện (`DRAFT` hoặc `OPEN`) |
| `POST` | `/api/v1/fin/collection-periods/{id}/open` | `ACCOUNTANT` | Mở kỳ thu (`DRAFT -> OPEN`) |
| `POST` | `/api/v1/fin/collection-periods/{id}/close` | `ACCOUNTANT` | Đóng kỳ thu (`CLOSED` – không sinh thêm nghĩa vụ, không hủy giao dịch thuộc kỳ) |

Quy tắc chính:
- Mã kỳ (`code`) duy nhất; `endDate >= startDate`; `dueDate >= startDate`; không trùng khoảng thời gian cùng `feeTypeId`.
- Khoản bắt buộc phải có `FeePolicy` hiệu lực tại `startDate`. Đợt đóng góp tự nguyện (`mandatory = false`) mặc định `defaultAmount = 0` (`BR-FIN-008`).
- `FeeType` đang có kỳ thu `OPEN` sẽ bị chặn ngừng sử dụng (`UC-FIN-001`).

---

## 3. Nghĩa vụ thu của hộ (`UC-FIN-004`)

| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/fin/collection-periods/{periodId}/charges/preview` | `ACCOUNTANT` | Xem trước danh sách hộ, số tiền và số dòng bỏ qua trước khi sinh |
| `POST` | `/api/v1/fin/collection-periods/{periodId}/charges/generate` | `ACCOUNTANT` | Sinh hàng loạt `HouseholdCharge` kèm snapshot trong 1 transaction (idempotent) |
| `GET` | `/api/v1/fin/charges` | `ADMIN`, `ACCOUNTANT` | Tra cứu nghĩa vụ thu (`collectionPeriodId`, `feeTypeId`, `householdId`, `unitId`, `status`, `fromDate`, `toDate`, `keyword`) |
| `GET` | `/api/v1/fin/charges/{id}` | `ADMIN`, `ACCOUNTANT` | Chi tiết nghĩa vụ thu |
| `POST` | `/api/v1/fin/charges/{id}/cancel` | `ACCOUNTANT` | Hủy nghĩa vụ thu (chỉ khi chưa phát sinh thanh toán) |
| `POST` | `/api/v1/fin/charges/{id}/regenerate` | `ACCOUNTANT` | Hủy và sinh lại nghĩa vụ thu của hộ với snapshot hiện hành (LC3) |

Quy tắc chính:
- Chỉ sinh cho Unit có Household `ACTIVE` tại ngày bắt đầu kỳ (`BR-FIN-017`) khi kỳ ở trạng thái `OPEN` (`BR-FIN-018`).
- Lưu snapshot `unitPriceSnapshot`, `areaM2Snapshot`, `quantitySnapshot`, `unitId`, `householdId` (`BR-FIN-005`, `BR-FIN-007`).
- Sử dụng khóa lạc quan `@Version` trên `HouseholdCharge` (`BR-FIN-013`).

---

## 4. Thanh toán (`UC-FIN-005`) & Hủy giao dịch (`UC-FIN-006`)

| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/fin/payments` | `ACCOUNTANT` | Ghi nhận thanh toán (`CASH` / `BANK_TRANSFER`) |
| `POST` | `/api/v1/fin/payments/{id}/void` | `ACCOUNTANT` | Hủy giao dịch sang `VOIDED` kèm lý do bắt buộc (không xóa vật lý) |
| `GET` | `/api/v1/fin/payments` | `ADMIN`, `ACCOUNTANT` | Tra cứu lịch sử giao dịch (`householdChargeId`, `status`, `keyword`) |
| `GET` | `/api/v1/fin/payments/by-charge/{chargeId}` | `ADMIN`, `ACCOUNTANT` | Danh sách giao dịch của một nghĩa vụ thu (gồm cả `VOIDED`) |

Quy tắc chính:
- `amountReceived > 0` (`DECIMAL(15,2)`), `paidAt` không ở tương lai; `BANK_TRANSFER` bắt buộc có `referenceNo` duy nhất (`FR-FIN-013`).
- Thanh toán vượt không bị từ chối: `amountApplied = min(amountReceived, remaining)`, phần vượt ghi riêng vào `overpaidAmount` (`BR-FIN-012`). Nếu charge đã `PAID`, yêu cầu `confirmOverpayment = true`.
- Đóng góp tự nguyện (`amountDue = 0`): tự động cập nhật `amountDue` bằng số tiền hộ đóng (`UC-FIN-005 LC4`).
- Hủy giao dịch (`VOIDED`) bị chặn nếu kỳ thu đã `CLOSED`; sau khi hủy tự động tính lại `amountPaid`, `overpaidAmount` và `status` của charge (`BR-FIN-010`, `BR-FIN-014`).

---

## 5. Theo dõi công nợ & Tích hợp liên module (`UC-FIN-007`)

| Method | Endpoint | Quyền | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/fin/debts/summary` | `ADMIN`, `ACCOUNTANT` | Tổng hợp công nợ (`totalAmountDue`, `totalAmountPaid`, `totalRemainingAmount`, `totalOverpaidAmount`, số lượng theo trạng thái và danh sách chi tiết) |
| `GET` | `/api/v1/fin/debts/charges/{chargeId}/history` | `ADMIN`, `ACCOUNTANT` | Chi tiết công nợ kèm toàn bộ lịch sử giao dịch (gồm `POSTED` & `VOIDED`) |

Tích hợp liên module:
- `FinDebtCheckProviderImpl` (`FinanceDebtCheckProvider`): cung cấp `hasUnpaidDebt(householdId)` và `hasUnitCharges(unitId)` cho `HOM` (`UC-HOM-001`, `UC-HOM-003`).
- `FinSummaryQueryProviderImpl` (`FinanceSummaryQueryProvider`): cung cấp dữ liệu công nợ thật cho Tra cứu tổng hợp `REP` (`UC-REP-002`).

## 6. Bảng kê / Thông báo thu phí (`UC-FIN-008`)

Quyền: `ACCOUNTANT`, `ADMIN`. `RESIDENT_MANAGER` nhận `403`; chưa đăng nhập nhận `401`. Chỉ đọc dữ liệu, không gửi Email/SMS (BR-FIN-016). Số liệu lấy từ snapshot của Household Charge (BR-FIN-005); charge `CANCELLED` bị loại.

### 6.1. Xem trước – `GET /api/v1/fin/statements/preview`

| Tham số | Bắt buộc | Mô tả |
| :--- | :--- | :--- |
| `collectionPeriodId` | Có | ID kỳ thu |
| `householdIds` | Không | Danh sách ID hộ, phân tách bằng dấu phẩy; bỏ trống = toàn bộ hộ có nghĩa vụ trong kỳ |

Kết quả (`data`): thông tin kỳ, `householdCount`, `totalAmountDue/Paid/Remaining`, `statements[]` (mỗi hộ: `unitCode`, `householdCode`, `lines[]` gồm `feeTypeName`, `formula` dạng `85,50 m² × 7.000 = 598.500`, `amountDue`, `amountPaid`, `remaining`, `status`), `skippedHouseholds[]` (hộ được chọn nhưng không có nghĩa vụ trong kỳ).

Lỗi: `400` kỳ chưa sinh nghĩa vụ (cần UC-FIN-004) hoặc phạm vi không có hộ nào; `404` kỳ không tồn tại.

### 6.2. Xuất file – `GET /api/v1/fin/statements/export`

| Tham số | Bắt buộc | Mô tả |
| :--- | :--- | :--- |
| `collectionPeriodId` | Có | ID kỳ thu |
| `householdIds` | Không | Như trên |
| `format` | Có | `PDF` hoặc `EXCEL` |
| `mode` | Không | `NOTICE` (mặc định, mỗi hộ một trang thông báo) hoặc `SUMMARY` (bảng kê tổng hợp toàn kỳ). Excel luôn là bảng tổng hợp |

Trả về tệp nhị phân (`application/pdf` hoặc `.xlsx`) kèm `Content-Disposition`. Mỗi lần xuất ghi Audit Log `FIN_STATEMENT_EXPORTED` (BR-REP-002).

## 7. Phí gửi xe theo từng phương tiện (UC-FIN-004 LC1, UC-PRK-004)

Khoản thu có phương thức `PER_VEHICLE` lấy số xe từ phân hệ PRK qua interface `BillableVehicleProvider` (chỉ đọc). Xe đủ điều kiện (BR-PRK-004): `ACTIVE`, có đăng ký `APPROVED` hiệu lực tại **ngày bắt đầu kỳ** (ngày chốt), thuộc căn hộ có hộ `ACTIVE`. Số phải thu = số xe đủ điều kiện × đơn giá; mỗi xe tạo một dòng `charge_items` (biển số, loại xe, đơn giá snapshot) nên không đổi khi dữ liệu xe thay đổi sau đó (BR-FIN-005).

**Quy ước mã khoản thu** (vì mỗi Fee Policy chỉ có một đơn giá, xe máy và ô tô có giá khác nhau – BR-PRK-006):

| Mã loại khoản thu | Xe được tính |
| :--- | :--- |
| `PRK` | Mọi loại xe (cùng một đơn giá) |
| `PRK_MOTORBIKE` | Chỉ xe máy (ví dụ 70.000 đ/xe/tháng) |
| `PRK_CAR` | Chỉ ô tô (ví dụ 1.200.000 đ/xe/tháng) |

Để thu phí xe máy và ô tô: tạo hai loại khoản thu `PRK_MOTORBIKE`, `PRK_CAR` (nhóm PARKING), mỗi loại một Fee Policy `PER_VEHICLE` với đơn giá riêng, rồi tạo kỳ thu và sinh nghĩa vụ cho từng loại. Bảng kê/thông báo (UC-FIN-008) hiển thị chi tiết từng biển số dưới dòng phí gửi xe (`lines[].items[]` trong API xem trước; dòng phụ trong PDF và Excel).
