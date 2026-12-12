# Hướng dẫn Vận hành & Đào tạo Chuyển giao cho Ban Quản Trị BlueMoon

> **Mã hạng mục:** `WBS 4.3` & `WBS 4.3.2` — Đào tạo vận hành cho cán bộ Ban Quản Trị (`NFR-USA-001`)  
> **Đối tượng sử dụng:** Quản trị viên hệ thống (`ADMIN`), Cán bộ Quản lý cư dân (`RESIDENT_MANAGER`), Nhân viên Kế toán (`ACCOUNTANT`)  
> **Ứng dụng:** BlueMoon Desktop Client (JavaFX 21) kết nối BlueMoon Backend (`http://localhost:8080`)

---

## 1. Khởi động Hệ thống & Đăng nhập Lần đầu

### 1.1. Khởi chạy trên máy trạm Windows
1. **Khởi chạy máy chủ Backend** (chỉ thực hiện trên máy chủ nội bộ hoặc máy test cục bộ):
   - Nhấp đúp tệp `run-backend.bat` ở thư mục gốc dự án (hoặc chạy `mvn spring-boot:run` trong thư mục `backend/`).
   - Chờ đến khi cửa sổ dòng lệnh hiển thị `Started BlueMoonApplication`.
2. **Khởi chạy ứng dụng Desktop Client**:
   - Mở terminal tại thư mục `desktop-client/` và chạy `mvn javafx:run` (hoặc chạy tệp đóng gói `.jar` đã bàn giao).
   - Nếu máy chủ đặt ở địa chỉ LAN khác, khởi chạy với tham số `-Dbluemoon.api=http://<IP_MAY_CHU>:8080`.

### 1.2. Đăng nhập & Đổi mật khẩu bắt buộc (`UC-AAS-001`, `UC-AAS-002`)
1. Ở màn hình đăng nhập, nhập **Tên đăng nhập** và **Mật khẩu** do Quản trị viên cấp (lần đầu thiết lập hệ thống: `admin` / `Admin@12345`).
2. Với tài khoản mới tạo hoặc vừa đặt lại mật khẩu, hệ thống bắt buộc chuyển sang màn hình **Đổi mật khẩu lần đầu** trước khi mở các chức năng nghiệp vụ.
3. Mật khẩu mới phải đáp ứng chính sách an toàn (tối thiểu 8 ký tự, gồm chữ hoa, chữ thường, chữ số và ký tự đặc biệt).

> [!IMPORTANT]
> Sau 5 lần đăng nhập sai liên tiếp, tài khoản sẽ tạm khóa bảo mật. Cán bộ liên hệ `ADMIN` để mở khóa hoặc cấp lại mật khẩu tạm.

---

## 2. Phân quyền & Giao diện Làm việc theo Vai trò

| Chức năng trên thanh điều hướng | `ADMIN` | `RESIDENT_MANAGER` | `ACCOUNTANT` |
| :--- | :---: | :---: | :---: |
| Quản lý tài khoản & Nhật ký thao tác (`AAS`) | Toàn quyền | — | — |
| Quản lý Hồ sơ nhân sự nội bộ (`HRM`) | Toàn quyền | — | — |
| Quản lý Căn hộ, Hộ gia đình, Nhân khẩu (`HOM`) | Chỉ đọc + Xuất | **Toàn quyền** | Chỉ đọc + Xuất (CCCD bị che `****XXXX`) |
| Tạm trú / Tạm vắng, Lịch sử & Cảnh báo hết hạn (`HOM`) | Xem | **Toàn quyền** | Xem (CCCD bị che) |
| Quản lý Khoản thu, Kỳ thu, Công nợ (`FIN`) | Cấu hình chính sách | — | **Toàn quyền nghiệp vụ thu** |
| Báo cáo Nhân khẩu & Biến động Tháng (`UC-REP-003`) | Xem + Xuất | **Xem + Xuất** | — |
| Xuất Báo cáo theo Mẫu (`UC-REP-004`) | Toàn bộ mẫu | Mẫu Nhân khẩu & Biến động | Mẫu Tài chính & Công nợ |
| Tra cứu Tổng hợp Đa phân hệ (`UC-REP-001`) | Toàn bộ 3 khối | Cư trú + Phương tiện | Cư trú (che CCCD) + Công nợ |

---

## 3. Quy trình Vận hành Nghiệp vụ Căn hộ & Cư dân (`RESIDENT_MANAGER`)

### 3.1. Tạo Căn hộ và Ghi nhận Chủ sở hữu / Người thuê (`UC-HOM-001`, `UC-HOM-002`)
1. Chọn mục **Căn hộ** → nhấn **Thêm căn hộ**, nhập mã căn hộ (vd: `A1205`), loại căn hộ (`APARTMENT` / `PENTHOUSE` / `SHOPHOUSE`), số tầng và diện tích ($m^2$).
2. Chọn căn hộ trong danh sách → mở tab **Chủ sở hữu / Đại diện thuê** → nhấn **Thêm bên liên quan**, chọn vai trò `OWNER` hoặc `TENANT`, nhập họ tên, số CCCD/CMND, SĐT và ngày hiệu lực.

### 3.2. Lập Hộ gia đình, Thêm Nhân khẩu & Đổi Chủ hộ (`UC-HOM-003`, `UC-HOM-004`, `UC-HOM-005`)
1. Chọn mục **Hộ gia đình** → nhấn **Tạo hộ mới** → chọn căn hộ còn trống hộ đang hoạt động, nhập mã hộ (vd: `HH-A1205-01`), ngày bắt đầu và thông tin **Chủ hộ** (hệ thống tự động gắn quan hệ `Chủ hộ`).
2. Để thêm thành viên vào hộ: mở chi tiết hộ → nhấn **Thêm nhân khẩu** → điền họ tên, ngày sinh, giới tính, số CCCD (nếu có), quan hệ với chủ hộ, loại cư trú (`PERMANENT_RESIDENCE` / `TEMPORARY_RESIDENCE`) và ngày chuyển đến.
3. Khi cần **Thay đổi chủ hộ**: nhấn **Đổi chủ hộ**, chọn thành viên kế nhiệm trong hộ, chọn ngày hiệu lực, nhập lý do và cập nhật lại quan hệ của chủ hộ cũ.
4. Khi nhân khẩu chuyển đi: nhấn **Tách / Rời hộ** và nhập ngày rời đi (hệ thống đóng trạng thái cư trú, không xóa dữ liệu lịch sử). Nếu nhân khẩu đang là chủ hộ, cần thực hiện bước **Đổi chủ hộ** trước.

### 3.3. Đăng ký, Gia hạn & Chấm dứt Tạm trú / Tạm vắng (`UC-HOM-006`)
1. Mở hồ sơ nhân khẩu đang cư trú → chọn tab **Tạm trú / Tạm vắng**.
2. Nhấn **Đăng ký tạm trú** (hoặc **Đăng ký tạm vắng**), nhập:
   - **Từ ngày / Đến ngày:** Thời hạn tối thiểu **30 ngày** theo quy định (`BR-HOM-009`), không được chồng lấn với hồ sơ đang hiệu lực.
   - **Số giấy xác nhận / Địa chỉ nơi đến / Lý do.**
3. Trước khi hết hạn, cán bộ có thể nhấn **Gia hạn** (nhập ngày kết thúc mới lớn hơn ngày cũ) hoặc **Chấm dứt sớm** nếu cư dân kết thúc lưu trú trước thời hạn.

### 3.4. Theo dõi Lịch sử Biến động & Xử lý Cảnh báo Hết hạn (`UC-HOM-008`, `UC-HOM-009`)
- **Lịch sử biến động (`UC-HOM-008`):** Mở mục **Lịch sử nhân khẩu**, lọc theo mã hộ, họ tên nhân khẩu, loại biến động (`RESIDENT_ADDED`, `RESIDENT_REMOVED`, `HEAD_CHANGED`, `TEMPORARY_RESIDENCE_REGISTERED`, ...) và khoảng thời gian. Dữ liệu chỉ đọc để phục vụ đối chiếu với Công an phường.
- **Cảnh báo hết hạn (`UC-HOM-009`):** Mỗi 07:00 sáng hệ thống tự động quét danh sách tạm trú/tạm vắng. Cán bộ mở màn hình **Cảnh báo tạm trú/tạm vắng**, chọn ngưỡng ngày (mặc định **14 ngày**, tối đa 90 ngày). Các hồ sơ **Quá hạn (`OVERDUE`)** luôn hiển thị trên cùng để ưu tiên nhắc cư dân làm thủ tục gia hạn.

---

## 4. Lập & Xuất Báo cáo Nhân khẩu Tháng (`UC-REP-003`, `UC-REP-004`)

### 4.1. Xem và Xuất Báo cáo Tổng hợp Tháng (`UC-REP-003`)
1. Trên thanh menu trái, chọn **Báo cáo nhân khẩu tháng** (`ResidentReportView`).
2. Chọn **Tháng / Năm** cần tổng hợp (hỗ trợ cả các tháng quá khứ — hệ thống tự động tái dựng số liệu tại thời điểm cuối tháng đó).
3. Kiểm tra 3 khu vực dữ liệu:
   - **Thẻ KPI tổng quan:** Tổng số hộ đang ở, tổng nhân khẩu, số thường trú, tạm trú, tạm vắng và tổng biến động trong tháng.
   - **Bảng danh sách nhân khẩu cuối kỳ** và **Bảng biến động phát sinh trong tháng**.
4. Nhấn **Xuất Excel (.xlsx)** (tệp gồm 3 sheet: *Tổng hợp*, *Danh sách nhân khẩu*, *Biến động tháng*) hoặc **Xuất PDF (.pdf)** (đã nhúng font tiếng Việt Unicode, sẵn sàng in ký đóng dấu nộp cơ quan chức năng).

### 4.2. Xuất Báo cáo theo Mẫu Cấu hình (`UC-REP-004`)
1. Chọn mục **Xuất báo cáo theo mẫu** (`ReportExportView`).
2. Chọn loại báo cáo:
   - `RESIDENT_MONTHLY` — Danh sách nhân khẩu theo tháng.
   - `RESIDENT_CHANGES` — Danh sách biến động nhân khẩu trong tháng.
3. Chọn **Mẫu biểu**:
   - Mẫu `GENERAL`: tự động ẩn các cột nhạy cảm (CCCD, SĐT, quê quán) để gửi nội bộ/công bố chung.
   - Mẫu `RESIDENT_AUTHORITY` / `RESIDENT_CHANGES_AUTHORITY`: giữ đầy đủ thông tin định danh phục vụ báo cáo Công an phường / cơ quan quản lý cư trú.
4. Chọn định dạng **Excel** hoặc **PDF** và chọn thư mục lưu tệp trên máy.

---

## 5. Tra cứu Tổng hợp & Quy trình Kế toán (`UC-REP-001`, `FIN`)

- **Tra cứu tổng hợp (`UC-REP-001`):** Nhập từ khóa (mã căn hộ, tên cư dân, biển số xe hoặc 4 số cuối CCCD) vào ô tìm kiếm nhanh để xem đồng thời thông tin cư trú, phương tiện và tình trạng công nợ theo phạm vi vai trò.
- **Kế toán (`ACCOUNTANT`):** Khi tra cứu danh sách căn hộ/nhân khẩu để lập kỳ thu phí, số CCCD tự động hiển thị dạng `****1234` để bảo vệ dữ liệu cá nhân cư dân; mọi thao tác lập hóa đơn, ghi nhận thanh toán và đối soát công nợ thực hiện trong phân hệ **Tài chính – Thu phí**.

---

## 6. Xử lý Sự cố Thường gặp (Troubleshooting)

| Thông báo lỗi / Hiện tượng | Nguyên nhân phổ biến | Cách khắc phục |
| :--- | :--- | :--- |
| *"Không thể kết nối máy chủ"* | Backend chưa chạy hoặc sai địa chỉ `BLUEMOON_API`. | Kiểm tra cửa sổ `run-backend.bat` đang mở trên cổng `8080` và kiểm tra kết nối mạng LAN. |
| *"Phiên đăng nhập đã hết hạn"* | Token JWT quá hạn hoặc tài khoản vừa bị đổi mật khẩu/khóa. | Đăng nhập lại bằng tài khoản của bạn. |
| *"403 Forbidden / Không có quyền truy cập"* | Tài khoản không thuộc vai trò được phép gọi chức năng (vd: `ACCOUNTANT` mở `UC-REP-003`). | Kiểm tra lại bảng phân quyền ở Mục 2 hoặc liên hệ `ADMIN`. |
| *"Thời hạn tạm trú/tạm vắng tối thiểu 30 ngày"* | Khoảng cách từ `fromDate` đến `toDate` nhỏ hơn 30 ngày (`BR-HOM-009`). | Điều chỉnh ngày kết thúc bảo đảm tối thiểu 30 ngày. |
| *"Số CCCD/CMND đã tồn tại trong hệ thống"* | Nhân khẩu đã có hồ sơ trước đó (trùng HMAC-SHA256). | Tra cứu lại nhân khẩu cũ thay vì tạo mới trùng lặp. |
| *"Không thể tách chủ hộ đang hoạt động"* | Nhân khẩu đang giữ vai trò chủ hộ (`BR-HOM-007`). | Thực hiện chức năng **Đổi chủ hộ** sang thành viên khác trước khi tách hộ. |

---

## 7. Chương trình Đào tạo Thực hành 60 Phút (Checklist Bàn giao `WBS 4.3.2`)

Khóa đào tạo trực tiếp cho cán bộ BQT BlueMoon được đánh giá đạt (`NFR-USA-001`) khi cán bộ hoàn thành độc lập các bài thực hành sau mà không cần can thiệp kỹ thuật:

- [ ] **Bài 1 (10 phút — Quản trị `ADMIN`):** Đăng nhập tài khoản mặc định, đổi mật khẩu lần đầu, tạo mới 1 tài khoản `RESIDENT_MANAGER` và 1 tài khoản `ACCOUNTANT`, kiểm tra Nhật ký thao tác (`Audit Log`).
- [ ] **Bài 2 (15 phút — Căn hộ & Hộ gia đình `RESIDENT_MANAGER`):** Tạo căn hộ mới, gán chủ sở hữu, lập hộ gia đình kèm chủ hộ, thêm 2 nhân khẩu mới và thực hiện đổi chủ hộ.
- [ ] **Bài 3 (15 phút — Tạm trú/Tạm vắng & Cảnh báo `RESIDENT_MANAGER`):** Đăng ký 1 hồ sơ tạm trú ≥ 30 ngày, gia hạn hồ sơ, kiểm tra màn hình **Lịch sử biến động** và **Cảnh báo hết hạn**.
- [ ] **Bài 4 (10 phút — Báo cáo Tháng `RESIDENT_MANAGER` / `ADMIN`):** Mở **Báo cáo nhân khẩu tháng**, lọc dữ liệu tháng hiện tại và 1 tháng quá khứ, xuất thành công 1 tệp Excel (`.xlsx`) và 1 tệp PDF (`.pdf`) tiếng Việt rõ nét.
- [ ] **Bài 5 (10 phút — Bảo mật & Phân quyền `ACCOUNTANT`):** Đăng nhập bằng tài khoản `ACCOUNTANT`, xác nhận số CCCD được che dạng `****XXXX` khi tra cứu cư dân và không thể sửa dữ liệu nhân khẩu.
