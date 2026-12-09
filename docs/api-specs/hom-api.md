# Đặc tả API Phân hệ Căn hộ, Hộ gia đình & Nhân khẩu (HOM)

Phạm vi: `UC-HOM-001` .. `UC-HOM-009` (`BR-HOM-001` .. `BR-HOM-013`).

---

## 1. Quy ước chung

| Thuộc tính | Quy định |
| :--- | :--- |
| Đường dẫn gốc | `http://localhost:8080/api/v1/hom` |
| Xác thực | `Authorization: Bearer <accessToken>` |
| Quyền ghi dữ liệu | Chỉ `RESIDENT_MANAGER` được thêm, cập nhật, đổi chủ hộ, ghi nhận biến động và cấu hình cảnh báo. |
| Quyền tra cứu & xuất Excel | `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` (`UC-HOM-001` LC4, `UC-HOM-007`). |
| Hiển thị CCCD/CMND | `ADMIN` và `RESIDENT_MANAGER` nhận số đầy đủ; `ACCOUNTANT` nhận chuỗi che `****1234`. |
| Loại không gian (`UnitType`) | `APARTMENT`, `PENTHOUSE`, `KIOSK` |
| Loại cư trú (`ResidenceType`) | `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE` |
| Vòng đời nhân khẩu (`ResidentLifecycleStatus`) | `ACTIVE`, `MOVED_OUT`, `DECEASED` |

---

## 2. Căn hộ / Unit (`UC-HOM-001`, `UC-HOM-007`)

- `GET /api/v1/hom/units`: Lọc theo `includeInactive`, `unitType`, `floorNumber`, `minArea`, `maxArea`, `occupied`, `keyword`, kèm tham số phân trang `page`, `size`, `sortBy`, `sortDir`. Trạng thái `occupancyStatus` (`"Đang ở"` / `"Trống"`) được suy ra tự động từ sự tồn tại của hộ gia đình `ACTIVE` tại căn hộ (`BR-HOM-004`).
- `GET /api/v1/hom/units/export`: Xuất kết quả lọc hiện hành ra tệp `.xlsx` (`application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`) và ghi Audit Log `HOM_EXPORTED`.
- `GET /api/v1/hom/units/{id}`: Trả thông tin căn hộ kèm danh sách chủ sở hữu/người đại diện thuê đang có hiệu lực (`activeParties`).
- `POST /api/v1/hom/units` (`RESIDENT_MANAGER`): Tạo mới căn hộ. `unitCode` phải khớp biểu thức cấu hình `app.hom.unit-code-regex` (mặc định `^[A-Z]\d{3,4}$`) và duy nhất; `areaM2 > 0`, tối đa 2 chữ số thập phân.
- `PUT /api/v1/hom/units/{id}` (`RESIDENT_MANAGER`): Cập nhật `unitType`, `floorNumber`, `areaM2`. Nếu căn hộ đã từng có hộ cư trú hoặc phát sinh khoản thu, phản hồi kèm trường `warning` nhắc việc giữ nguyên snapshot các kỳ thu trước (`BR-FIN-005`).
- `PATCH /api/v1/hom/units/{id}/deactivate` (`RESIDENT_MANAGER`): Ngừng sử dụng căn hộ. Trả `409 Conflict` nếu căn hộ đã phát sinh hộ gia đình hoặc nghĩa vụ thu (`Charge`).

---

## 3. Chủ sở hữu & Người đại diện thuê (`UC-HOM-002`)

- `GET /api/v1/hom/units/{unitId}/parties`: Liệt kê lịch sử `OWNER` và `TENANT_REPRESENTATIVE` của căn hộ.
- `POST /api/v1/hom/units/{unitId}/parties` (`RESIDENT_MANAGER`): Ghi nhận bản ghi mới. Hệ thống từ chối `409 Conflict` nếu khoảng thời gian `[validFrom, validTo]` chồng lấn với một bản ghi cùng `partyRole` trên cùng căn hộ (`BR-HOM-006`).
- `PUT /api/v1/hom/unit-parties/{partyId}` (`RESIDENT_MANAGER`): Cập nhật thông tin liên hệ và khoảng hiệu lực.
- `PATCH /api/v1/hom/unit-parties/{partyId}/end` (`RESIDENT_MANAGER`): Đóng hiệu lực bản ghi bằng trường `validTo` (`validTo >= validFrom`).

---

## 4. Hộ gia đình & Chủ hộ (`UC-HOM-003`, `UC-HOM-004`)

- `GET /api/v1/hom/households`: Lọc theo `status` (`ACTIVE`, `ENDED`), `unitCode`, `keyword`.
- `GET /api/v1/hom/households/{id}`: Chi tiết hộ, danh sách thành viên (`members`) và lịch sử phân công chủ hộ (`headHistory`).
- `POST /api/v1/hom/households` (`RESIDENT_MANAGER`): Tạo hộ gia đình `ACTIVE` kèm chủ hộ ban đầu trong cùng một giao dịch (sử dụng khóa bi quan trên `Unit` để bảo đảm mỗi căn hộ có tối đa một hộ `ACTIVE` — `BR-HOM-003`). Chủ hộ mới yêu cầu bắt buộc họ tên, ngày sinh, giới tính, CCCD/CMND (9 hoặc 12 chữ số, duy nhất) và số điện thoại 10 chữ số; trường `email` là tùy chọn.
- `PUT /api/v1/hom/households/{id}` (`RESIDENT_MANAGER`): Cập nhật mã hộ, ngày bắt đầu cư trú hoặc thông tin liên hệ chủ hộ.
- `POST /api/v1/hom/households/{id}/change-head` (`RESIDENT_MANAGER`): Đổi chủ hộ sang thành viên `ACTIVE` khác trong hộ (`effectiveDate` không được trước `fromDate` của chủ hộ hiện tại — `BR-HOM-005`), hoặc xác nhận để hộ tạm khuyết chủ hộ qua cờ `confirmWithoutNewHead = true` (`UC-HOM-004` LC1).
- `POST /api/v1/hom/households/{id}/end` (`RESIDENT_MANAGER`): Kết thúc cư trú (`ENDED`). Trả `409 Conflict` nếu hộ vẫn còn thành viên `ACTIVE` chưa chuyển đi hoặc chuyển hộ (`BR-HOM-013`). Nếu hộ còn công nợ chưa thanh toán, vẫn kết thúc cư trú nhưng gắn cảnh báo giữ nguyên công nợ ở hộ cũ (`BR-FIN-007`).

---

## 5. Nhân khẩu, Tạm trú/Tạm vắng, Lịch sử & Cảnh báo (`UC-HOM-005` .. `UC-HOM-009`)

- `GET /api/v1/hom/residents`: Tra cứu kết hợp theo `fullName` (gần đúng), `nationalId` (khớp chính xác 9 hoặc 12 chữ số), `lifecycleStatus`, `unitCode`, `floorNumber`, `residenceType`, `relationshipToHead`.
- `GET /api/v1/hom/residents/export`: Xuất danh sách nhân khẩu theo bộ lọc hiện hành ra tệp `.xlsx` phục vụ Công an Phường/Tổ dân phố (`FR-HOM-012`), ghi Audit Log `HOM_EXPORTED` (CCCD tự động che với `ACCOUNTANT`).
- `GET /api/v1/hom/residents/{id}`: Xem chi tiết nhân khẩu.
- `POST /api/v1/hom/households/{householdId}/residents` (`RESIDENT_MANAGER`): Thêm nhân khẩu vào hộ `ACTIVE`. Số CCCD/CMND có thể để trống đối với trẻ em (`BR-HOM-007`). Nếu `residenceType` là `TEMPORARY_RESIDENCE` hoặc `TEMPORARY_ABSENCE`, bắt buộc đính kèm đối tượng `temporaryResidence` hoặc `temporaryAbsence` ngay trong cùng yêu cầu.
- `PUT /api/v1/hom/residents/{id}` (`RESIDENT_MANAGER`): Cập nhật thông tin nhân khẩu (từ chối `400` nếu nhân khẩu ở trạng thái `DECEASED`).
- `POST /api/v1/hom/residents/{id}/lifecycle` (`RESIDENT_MANAGER`): Chuyển trạng thái sang `MOVED_OUT` hoặc `DECEASED` (không xóa vật lý, không cho phục hồi từ `DECEASED` về `ACTIVE` — `BR-HOM-008`). Nếu người rời hộ là chủ hộ và hộ còn thành viên khác, phải truyền `newHeadResidentId` hoặc đặt `confirmWithoutNewHead = true`.
- `POST /api/v1/hom/residents/{id}/transfer` (`RESIDENT_MANAGER`): Chuyển nhân khẩu `ACTIVE` sang một hộ `ACTIVE` khác.
- `GET /api/v1/hom/memberships/{membershipId}/temporary-records`: Xem danh sách đợt tạm trú và tạm vắng của thành viên.
- `POST /api/v1/hom/memberships/{membershipId}/temporary-residences` & `PUT /api/v1/hom/temporary-residences/{id}` (`RESIDENT_MANAGER`): Ghi nhận, gia hạn hoặc kết thúc sớm (`endEarly = true`, trả loại cư trú về `PERMANENT_RESIDENCE`) đợt tạm trú. Thời hạn tạm trú bắt buộc từ 30 ngày trở lên (`BR-HOM-010`) và không chồng lấn thời gian.
- `POST /api/v1/hom/memberships/{membershipId}/temporary-absences` & `PUT /api/v1/hom/temporary-absences/{id}` (`RESIDENT_MANAGER`): Ghi nhận, gia hạn hoặc cập nhật ngày về thực tế (`actualEndDate`, trả loại cư trú về `PERMANENT_RESIDENCE`) cho đợt tạm vắng. Thời hạn dự kiến bắt buộc trên 3 tháng kèm lý do không rỗng (`BR-HOM-011`).
- `GET /api/v1/hom/histories`, `GET /api/v1/hom/residents/{residentId}/histories`, `GET /api/v1/hom/households/{householdId}/histories` (`RESIDENT_MANAGER`): Xem dòng thời gian biến động nhân khẩu (`UC-HOM-008`), lọc theo `fromDate`, `toDate` (`fromDate <= toDate`) và `eventType`.
- `GET /api/v1/hom/temporary-records/alerts`, `GET /api/v1/hom/temporary-records/alerts/config` & `PUT /api/v1/hom/temporary-records/alerts/config` (`RESIDENT_MANAGER`): Liệt kê các bản ghi tạm trú/tạm vắng sắp hết hạn hoặc đã quá hạn, xem và cấu hình ngưỡng số ngày báo trước (mặc định 7 ngày — `UC-HOM-009`).
