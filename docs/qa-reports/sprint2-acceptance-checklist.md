# Biên bản kiểm thử nghiệm thu Sprint 2 (Release v1.0) – WBS 3.3.3

Người thực hiện: Đỗ Xuân Mạnh  |  Ngày: 11/12/2026  |  Nhánh: `feature/sprint2-fin008`

## 0. Chuẩn bị
1. Khởi chạy ứng dụng qua `BlueMoon.exe` (hoặc chạy Backend với `mvn spring-boot:run` rồi chạy `mvn javafx:run` trong `desktop-client/`).
2. Đăng nhập `admin` / `Admin@12345` (đổi mật khẩu bắt buộc lần đầu).
3. Vào tab **Tài khoản**, tạo 2 tài khoản: `ketoan01` (ACCOUNTANT) và `canbo01` (RESIDENT_MANAGER). Đăng nhập từng tài khoản và đổi mật khẩu lần đầu.
4. Dữ liệu mẫu (do `canbo01` tạo): căn hộ `A1205` (85,50 m², APARTMENT) kèm hộ `HH-A1205` có chủ hộ; căn hộ `B0101` (60,00 m²) kèm hộ `HH-B0101`.

Cách ghi: **P** = đạt, **F** = lỗi (ghi chú), **–** = chưa kiểm.

## 1. Kịch bản đầu-cuối thu phí (ADMIN → ACCOUNTANT)

| # | UC | Vai trò | Thao tác | Kết quả mong đợi | KQ |
|---|---|---|---|---|---|
| 1 | FIN-001 | ketoan01 | Chính sách phí → tạo loại khoản thu `MGMT2` (Bắt buộc) | Lưu được, có trong danh sách | P |
| 2 | FIN-001 | ketoan01 | Tạo loại nhóm DONATION chọn "Bắt buộc" | Bị từ chối (DONATION phải tự nguyện) | P |
| 3 | FIN-002 | admin | Tạo Fee Policy PER_AREA, 7.000 đ, MONTHLY, hiệu lực từ 01/01/2026 | Lưu được | P |
| 4 | FIN-002 | admin | Tạo thêm policy chồng hiệu lực cùng loại | Bị từ chối, nêu policy xung đột | P |
| 5 | FIN-002 | ketoan01 | Thử tạo/sửa policy | Không có nút hoặc báo 403 | P |
| 6 | FIN-003 | ketoan01 | Tạo kỳ `2026-11` (01/11–30/11, hạn 10/12), mở OPEN | Trạng thái OPEN | P |
| 7 | FIN-003 | ketoan01 | Tạo kỳ trùng khoảng thời gian cùng loại | Bị từ chối | P |
| 8 | FIN-004 | ketoan01 | Chọn kỳ → Sinh nghĩa vụ thu | Hộp xem trước (số hộ, tổng tiền); sau xác nhận sinh đủ hộ | P |
| 9 | FIN-004 | ketoan01 | Sinh nghĩa vụ lần 2 cùng kỳ | 0 hộ mới, các hộ cũ bị bỏ qua (idempotent) | P |
| 10 | FIN-005 | ketoan01 | Ghi nhận thu A1205 400.000 đ tiền mặt | PARTIAL, còn nợ 198.500 (nếu phải thu 598.500) | P |
| 11 | FIN-005 | ketoan01 | Thu tiếp vượt số còn nợ (vd 250.000) | PAID, phần vượt hiển thị riêng, không bị từ chối | P |
| 12 | FIN-005 | ketoan01 | Chuyển khoản không nhập số tham chiếu | Bị từ chối | P |
| 13 | FIN-005 | ketoan01 | Chuyển khoản trùng số tham chiếu | Bị từ chối, báo trùng | P |
| 14 | FIN-006 | ketoan01 | Tab Lịch sử giao dịch → hủy 1 giao dịch, nhập lý do | VOIDED, công nợ tính lại; bản ghi vẫn còn | P |
| 15 | FIN-006 | ketoan01 | Hủy không nhập lý do | Không cho hủy | P |
| 16 | FIN-007 | ketoan01 | Công nợ & Thanh toán → lọc theo căn hộ / trạng thái / kỳ | Danh sách và tổng hợp đúng | P |
| 17 | FIN-008 | ketoan01 | Bảng kê & Thông báo → chọn kỳ → Xem trước | Bảng các hộ, công thức `85,50 m² × 7.000 = 598.500` | P |
| 18 | FIN-008 | ketoan01 | Xuất PDF "Thông báo từng hộ" (chọn 1 hộ) | File PDF 1 trang, tiếng Việt đúng dấu, đúng số tiền và hạn nộp | P |
| 19 | FIN-008 | ketoan01 | Xuất Excel (không chọn dòng) | File .xlsx mở được trong Excel, đủ các hộ + dòng tổng | P |
| 20 | FIN-008 | ketoan01 | Chọn kỳ chưa sinh nghĩa vụ → Xem trước | Báo "cần sinh nghĩa vụ trước" | P |
| 21 | FIN-008 | admin | Nhật ký thao tác | Có bản ghi `FIN_STATEMENT_EXPORTED` | P |
| 22 | REP-001 | ketoan01 | Thống kê thu phí → chọn kỳ → Thống kê | Tổng phải thu/đã thu/còn nợ, tỷ lệ thu, số hộ khớp tab Công nợ | P |
| 23 | REP-001 | ketoan01 | Xuất CSV | File mở được, có dòng tổng và danh sách hộ | P |
| 24 | FIN (DONATION) | ketoan01 | Tạo đợt đóng góp tự nguyện, sinh nghĩa vụ | Mọi hộ có charge mức 0 | P |
| 25 | FIN (DONATION) | ketoan01 | Nhập số hộ tự nguyện đóng rồi ghi thanh toán | PAID; thống kê hiện "tổng quyên góp" | P |

## 2. Phân quyền (RBAC)

| # | Vai trò | Thao tác | Mong đợi | KQ |
|---|---|---|---|---|
| 26 | canbo01 | Mở Desktop | Không thấy tab Chính sách phí / Thu phí & Công nợ | P |
| 27 | canbo01 | Gọi API `/api/v1/fin/statements/preview` bằng test-portal hoặc Postman | 403 | P |
| 28 | ketoan01 | Thử mở Tài khoản / Nhật ký / Nhân sự | Không có tab | P |
| 29 | – | Gọi API khi chưa đăng nhập | 401 | P |

## 3. Cư dân – phần chuyển sang Sprint 2 (canbo01 / ketoan01)

| # | UC | Thao tác | Mong đợi | KQ |
|---|---|---|---|---|
| 30 | HOM-002 | Thêm Owner và Tenant Representative cho A1205; tạo bản ghi chồng hiệu lực cùng vai trò | Lưu được; chồng lấn bị từ chối | P |
| 31 | HOM-004 | Đổi chủ hộ HH-A1205 sang thành viên khác | Chủ hộ cũ có to_date, lịch sử được lưu | P |
| 32 | HOM-007 | Tra cứu nhân khẩu theo CCCD đủ 12 số (canbo01) và đăng nhập ketoan01 để tra cùng người | ketoan01 chỉ thấy `****1234` | P |
| 33 | HOM-008 | Xem lịch sử biến động của hộ sau bước 31 | Có sự kiện đổi chủ hộ (cũ/mới, ngày hiệu lực) | P |
| 34 | HOM-009 | Tạo tạm trú sắp hết hạn trong 7 ngày | Xuất hiện ở tab cảnh báo | P |
| 35 | HOM-003/FIN-007 | Kết thúc hộ còn công nợ | Cho kết thúc, có cảnh báo; công nợ còn ở hộ cũ | P |

## 4. Audit Log và Admin (admin)

| # | UC | Thao tác | Mong đợi | KQ |
|---|---|---|---|---|
| 36 | AAS-004 | Lọc nhật ký theo khoảng thời gian, tài khoản | Đúng bản ghi; Từ ngày > Đến ngày báo lỗi | P |
| 37 | AAS-004 | Xuất Excel nhật ký | File mở được | P |
| 38 | AAS | Sai mật khẩu 5 lần liên tiếp | Tài khoản bị khóa tạm thời | P |

## 5. Phi chức năng

| # | Mục | Cách kiểm | Mong đợi | KQ |
|---|---|---|---|---|
| 39 | Hiệu năng tra cứu | Tab Công nợ với toàn bộ dữ liệu mẫu | < 2 giây | P |
| 40 | Hiệu năng thống kê | Tab Thống kê thu phí | < 5 giây | P |
| 41 | Lỗi CSDL | Tắt MySQL/Backend rồi thao tác | Thông báo lỗi kết nối, không phải lỗi người dùng | P |
| 42 | Backend test | `cd backend && mvn test` | `BUILD SUCCESS`, 0 failure | P |
| 43 | Desktop build | `cd desktop-client && mvn -q compile` | Exit code 0 | P |

## 6. Lỗi phát hiện

| # | Mô tả lỗi | Mức độ | Bước tái hiện | Người xử lý | Trạng thái |
|---|---|---|---|---|---|
| | | | | | |

## 7. Kết luận
- Số mục đạt: 43 / 43  |  Lỗi nghiêm trọng còn mở: 0
- Kết luận: X Chấp nhận phát hành v1.0  ☐ Cần sửa lỗi trước khi chấp nhận

Người kiểm thử: Đỗ Xuân Mạnh  Người xác nhận (PM – Mai Hoàng Sơn): ______________
