# Biên bản phỏng vấn Ban Quản trị (BQT) – Phân hệ Quản lý Cư dân & Căn hộ (HOM)

- **Mã công việc:** WBS `1.2.1`
- **Người phụ trách:** Lê Mai Phong
- **Đối tượng phỏng vấn:** Đại diện Ban Quản trị chung cư BlueMoon & Tổ trưởng tổ dân phố
- **Mục tiêu:** Thu thập quy trình hiện trạng (As-Is) và yêu cầu nghiệp vụ quản lý căn hộ, hộ gia đình, nhân khẩu, tạm trú/tạm vắng.

## 1. Nội dung trao đổi chính
1. **Cấu trúc tòa nhà & Căn hộ (Unit):**
   - Chung cư gồm 30 tầng (tầng 1 kiot, 4 tầng đế, 24 tầng nhà ở, 1 tầng penthouse).
   - Mã căn hộ cần duy nhất (định dạng 4 ký tự `[Tầng + Số phòng]`, ví dụ `0501`, hoặc kèm mã tòa).
   - Diện tích căn hộ lưu chính xác dạng số thập phân (`DECIMAL`), không giới hạn trần nghiệp vụ để làm căn cứ tính phí quản lý.
2. **Hộ gia đình & Chủ hộ (Household):**
   - Mỗi căn hộ tại một thời điểm chỉ có tối đa 1 hộ gia đình đang cư trú (`ACTIVE`).
   - Cần tách biệt rõ **Chủ sở hữu** (`OWNER`) và **Người đại diện thuê** (`TENANT_REPRESENTATIVE`) đối với căn hộ cho thuê.
   - Khi thay đổi chủ hộ phải lưu lại lịch sử các đời chủ hộ để đối soát công nợ cũ.
3. **Nhân khẩu & Cư trú (Resident):**
   - Hiện trạng kê khai bằng giấy tờ thủ công dễ sai sót CCCD (12 số), CMND (9 số), SĐT (10 số).
   - Phân loại rõ 3 hình thức cư trú (`PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`) tách biệt với trạng thái vòng đời (`ACTIVE`, `MOVED_OUT`, `DECEASED`).
   - Không được xóa vật lý hồ sơ nhân khẩu khi chuyển đi hoặc qua đời.
   - Tạm trú từ 30 ngày trở lên phải có ngày bắt đầu/kết thúc; tạm vắng trên 3 tháng phải có lý do và thời gian dự kiến.

## 2. Kết luận & Hành động tiếp theo
- Chuẩn hóa các quy tắc trên thành `FR-HOM-001` đến `FR-HOM-015` trong tài liệu SRS.
- Thiết kế script làm sạch dữ liệu Excel/giấy tờ cũ trước khi import vào hệ thống mới (`4.2.1`).
