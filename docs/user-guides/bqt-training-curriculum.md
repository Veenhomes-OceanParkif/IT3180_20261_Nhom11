# Giáo trình & Kịch bản Thực hành Đào tạo Vận hành Ban Quản Trị (WBS 4.3.2)

> **Mã hạng mục:** `WBS 4.3.2` — Đào tạo vận hành cho cán bộ BQT Blue Moon  
> **Yêu cầu phi chức năng mục tiêu:** `NFR-USA-001` — Cán bộ BQT không chuyên CNTT có thể làm chủ các thao tác nghiệp vụ cốt lõi trong **≤ 2 giờ đào tạo** (90 phút hướng dẫn + thực hành có kịch bản).  
> **Người phụ trách:** Hoàng Đức Doanh  
> **Phiên bản phần mềm:** BlueMoon `v2.0.1` (Backend JAR + Desktop Client JavaFX 21)

---

## 1. Môi trường & Bộ Dữ liệu Thực hành Chuẩn (`demo-seed.sql`)

Trước buổi đào tạo 15 phút, giảng viên khởi chạy ứng dụng ở chế độ dữ liệu mẫu qua `BlueMoon.exe` (hoặc chạy Backend với `--app.demo-seed.enabled=true`) và xác nhận các tài khoản + dữ liệu sẵn sàng:

| Vai trò đào tạo | Tài khoản | Mật khẩu | Hồ sơ nhân sự gắn kèm | Phạm vi thực hành chính |
| :--- | :--- | :--- | :--- | :--- |
| `ADMIN` | `admin` | `Admin@12345` | `NV001` — Nguyễn Minh Quân | Tài khoản, Audit Log, Nhân sự HRM, Chính sách phí, Tra cứu 3 khối |
| `RESIDENT_MANAGER` | `quanly` | `Demo@12345` | `NV002` — Trần Thu Hà | Căn hộ/Hộ/Nhân khẩu, Tạm trú/Tạm vắng, Quản lý gửi xe, Báo cáo cư dân |
| `ACCOUNTANT` | `ketoan` | `Demo@12345` | `NV003` — Lê Hoàng Nam | Kỳ thu, Sinh nghĩa vụ thu kèm phí xe, Ghi nhận thanh toán, Xuất sao kê, Tra cứu che CCCD |

**Dữ liệu căn hộ có sẵn để thực hành:**
- Căn hộ đã có hộ cư trú: `A1201` (Chủ sở hữu Phạm Văn Hùng, CCCD `001085001201`), `A1202`, `P3001`.
- Căn hộ trống sẵn sàng lập hộ mới: **`B1501`** (`APARTMENT`, tầng 15, `96.00 m²`), **`K101`** (`KIOSK`, tầng 1, `45.00 m²`).

---

## 2. Lịch trình Buổi Đào tạo (Tổng thời lượng: 90 phút)

| Khung giờ | Phần | Thời lượng | Nội dung chính | Học viên tham gia |
| :--- | :--- | :---: | :--- | :--- |
| `00' – 10'` | Phần 1 | 10 phút | Giới thiệu kiến trúc, đăng nhập, chính sách mật khẩu, khóa 5 lần sai (`BR-AAS-003`) và thanh tab phân quyền RBAC | Toàn bộ BQT |
| `10' – 25'` | Phần 2 | 15 phút | **Lab 1 (`ADMIN`):** Quản lý tài khoản, hồ sơ nhân sự `HRM`, cấu hình `Chính sách phí` và xuất `Nhật ký thao tác` | `ADMIN` (cả nhóm quan sát) |
| `25' – 50'` | Phần 3 | 25 phút | **Lab 2 & Lab 3 (`RESIDENT_MANAGER`):** Lập hộ tại `B1501`, thêm nhân khẩu, đổi chủ hộ, tạm trú ≥ 30 ngày, lịch sử & cảnh báo hết hạn, phê duyệt đăng ký xe & cấp thẻ xe (`PRK`) | `RESIDENT_MANAGER` |
| `50' – 70'` | Phần 4 | 20 phút | **Lab 4 (`ACCOUNTANT`):** Sinh nghĩa vụ thu tháng (tự động lấy phí gửi xe từ `PRK`), ghi nhận thanh toán nhiều lần, xuất sao kê Excel và kiểm chứng che CCCD `****1201` | `ACCOUNTANT` |
| `70' – 80'` | Phần 5 | 10 phút | **Lab 5 (`ADMIN` & `RESIDENT_MANAGER`):** Lập `Báo cáo cư dân` tháng, xuất Excel 3 sheet / PDF tiếng Việt, xuất báo cáo theo mẫu `GENERAL` vs `AUTHORITY`, và `Tra cứu tổng hợp` | Toàn bộ BQT |
| `80' – 90'` | Phần 6 | 10 phút | Hỏi đáp tình huống sự cố (Troubleshooting), chấm điểm thực hành độc lập & ký xác nhận đào tạo (`training-handover-checklist.md`) | Toàn bộ BQT |

---

## 3. Chi tiết Các Bài Thực hành (Hands-on Labs)

### Lab 1 — Quản trị Hệ thống & Chính sách Phí (`ADMIN`, 15 phút)
1. Đăng nhập bằng `admin` / `Admin@12345`.
2. Mở tab **Nhân sự**: tạo mới 1 hồ sơ nhân sự (vd: `NV004`, bộ phận `VHANH`, chức danh `QL_CUDAN`).
3. Mở tab **Tài khoản**: tạo mới tài khoản `quanly_test` (vai trò `RESIDENT_MANAGER`, gắn `NV004`), sau đó thử chức năng **Đặt lại mật khẩu** và **Khóa / Mở khóa tài khoản**.
4. Mở tab **Chính sách phí**: kiểm tra đơn giá `SVC` (theo $m^2$), `MGMT` và `PRK` (phân tách ô tô / xe máy / xe đạp).
5. Mở tab **Nhật ký thao tác**: lọc theo `admin` trong ngày hôm nay và nhấn **Xuất Excel**.
- **Kết quả kỳ vọng:** Tệp `.xlsx` ghi nhận đầy đủ các sự kiện tạo nhân sự, tạo/khóa tài khoản và `AUDIT_LOG_EXPORTED`.

### Lab 2 — Căn hộ, Hộ gia đình, Nhân khẩu & Tạm trú (`RESIDENT_MANAGER`, 15 phút)
1. Đăng nhập bằng `quanly` / `Demo@12345`.
2. Mở tab **Cư dân & căn hộ**:
   - Chọn căn hộ trống **`B1501`**, ghi nhận Chủ sở hữu mới (`OWNER`).
   - Lập hộ gia đình mới cho **`B1501`** kèm thông tin Chủ hộ.
   - Thêm 1 nhân khẩu thành viên vào hộ `B1501`.
   - Thử đăng ký **Tạm trú** thời hạn **15 ngày** → hệ thống phải báo lỗi `BR-HOM-009` (tối thiểu 30 ngày); chỉnh lại thành **60 ngày** → lưu thành công.
   - Thực hiện **Đổi chủ hộ** sang thành viên vừa thêm và kiểm tra lại tab **Lịch sử biến động** (`UC-HOM-008`).
3. Mở mục **Cảnh báo hết hạn** (`UC-HOM-009`): đặt ngưỡng `30` ngày, kiểm tra các hồ sơ quá hạn (`OVERDUE`) hiển thị trên cùng.
- **Kết quả kỳ vọng:** Hộ `B1501` chuyển sang trạng thái đang ở, lịch sử ghi nhận đủ các sự kiện `HOUSEHOLD_CREATED`, `RESIDENT_ADDED`, `TEMPORARY_RESIDENCE_REGISTERED`, `HEAD_CHANGED`.

### Lab 3 — Quản lý Gửi xe & Thẻ xe (`RESIDENT_MANAGER`, 10 phút)
1. Mở tab **Quản lý gửi xe** (`PrkView`):
   - Tạo 1 yêu cầu **Đăng ký xe** (loại `MOTORBIKE`, biển số `29B1-99888`) cho hộ `B1501`.
   - Nhấn **Phê duyệt** yêu cầu đăng ký xe.
   - Chuyển sang mục **Thẻ xe** → cấp mã thẻ vật lý cho xe `29B1-99888`, sau đó thử thao tác **Báo mất / Vô hiệu hóa** và cấp thẻ thay thế.
- **Kết quả kỳ vọng:** Xe `29B1-99888` xuất hiện ở trạng thái `ACTIVE` trong danh sách phương tiện và hiển thị trong khối Phương tiện khi tra cứu `B1501` ở tab **Tra cứu tổng hợp**.

### Lab 4 — Thu phí, Công nợ & Bảo mật CCCD (`ACCOUNTANT`, 20 phút)
1. Đăng nhập bằng `ketoan` / `Demo@12345`.
2. Kiểm tra bảo mật RBAC:
   - Xác nhận thanh điều hướng **không có** tab `Tài khoản`, `Quản lý gửi xe`, `Báo cáo cư dân`.
   - Mở tab **Tra cứu tổng hợp**, gõ `001085001201` (CCCD chủ hộ `A1201`) → xác nhận kết quả hiển thị số CCCD đã che **`****1201`**.
3. Mở tab **Thu phí & Công nợ**:
   - Chọn hoặc tạo kỳ thu tháng hiện tại → nhấn **Xem trước & Sinh nghĩa vụ thu** → xác nhận hộ `B1501` tự động có dòng phí gửi xe máy `29B1-99888` lấy từ `PRK`.
   - Ghi nhận thanh toán từng phần (50% tổng nợ) → xác nhận trạng thái chuyển `PARTIALLY_PAID`; ghi nhận nốt phần còn lại → chuyển `PAID`.
   - Nhấn **Xuất sao kê Excel** cho hộ `B1501`.
- **Kết quả kỳ vọng:** Tệp sao kê `.xlsx` hiển thị rõ từng khoản phí (`SVC`, `MGMT`, chi tiết từng xe `PRK`) và số dư công nợ chính xác `0 đ`.

### Lab 5 — Báo cáo Nhân khẩu Tháng & Xuất theo Mẫu (`RESIDENT_MANAGER` / `ADMIN`, 10 phút)
1. Đăng nhập bằng `quanly` / `Demo@12345`.
2. Mở tab **Báo cáo cư dân**: chọn tháng hiện tại, đối chiếu KPI (tổng hộ tăng thêm hộ `B1501`), nhấn **Xuất Excel (.xlsx)** và **Xuất PDF (.pdf)**, mở cả 2 tệp xác nhận font tiếng Việt rõ nét không lỗi chữ.
3. Mở tab **Xuất báo cáo**:
   - Xuất `RESIDENT_MONTHLY` với mẫu **`GENERAL`** → xác nhận **không có cột CCCD / SĐT**.
   - Xuất `RESIDENT_MONTHLY` với mẫu **`RESIDENT_AUTHORITY`** → xác nhận **có đầy đủ CCCD / SĐT** phục vụ nộp Công an phường.
- **Kết quả kỳ vọng:** Cán bộ phân biệt rõ khi nào dùng mẫu `GENERAL` (nội bộ) và khi nào dùng mẫu `AUTHORITY` (cơ quan quản lý cư trú).

---

## 4. Tiêu chí Đánh giá Đạt Khóa Đào tạo (`NFR-USA-001`)

Mỗi cán bộ BQT tham gia đào tạo được đánh giá **ĐẠT** khi thỏa mãn đồng thời:
1. Hoàn thành đúng vai trò của mình trong **≤ 20 phút** thao tác độc lập không cần giảng viên làm hộ.
2. Không vi phạm quy tắc bảo mật (biết tự đổi mật khẩu, không dùng chung tài khoản, phân biệt mẫu báo cáo `GENERAL` vs `AUTHORITY`).
3. Biết tự xử lý ít nhất 3 tình huống lỗi nghiệp vụ phổ biến (tạm trú < 30 ngày, không thể tách chủ hộ, khóa tài khoản 5 lần sai).
