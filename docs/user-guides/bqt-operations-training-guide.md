# Hướng dẫn Vận hành & Đào tạo Chuyển giao cho Ban Quản Trị BlueMoon (v2.0.1)

> **Mã hạng mục:** `WBS 4.3` & `WBS 4.3.2` — Đào tạo vận hành cho cán bộ Ban Quản Trị (`NFR-USA-001`)  
> **Đối tượng sử dụng:** Quản trị viên hệ thống (`ADMIN`), Cán bộ Quản lý cư dân (`RESIDENT_MANAGER`), Nhân viên Kế toán (`ACCOUNTANT`)  
> **Ứng dụng:** BlueMoon Desktop Client (JavaFX 21) kết nối BlueMoon Backend (`http://localhost:8080`, phiên bản `v2.0.1`)

---

## 1. Khởi động Hệ thống & Đăng nhập Lần đầu

### 1.1. Khởi chạy trên máy trạm Windows
1. **Khởi chạy nhanh 1-click trên máy đào tạo cục bộ**:
   - Nhấp đúp tệp `BlueMoon.exe` ở thư mục gốc dự án (hoặc tệp độc lập `BlueMoon-v2.0.1-Windows-x64.exe`). Trình khởi chạy sẽ tự động bật máy chủ Backend kèm dữ liệu mẫu `demo-seed.sql` và mở cửa sổ Desktop Client.
2. **Khởi chạy tách rời máy chủ Backend và máy trạm Desktop Client**:
   - Trên máy chủ: chạy `mvn spring-boot:run "-Dspring-boot.run.arguments=--app.demo-seed.enabled=true"` trong `backend/` (hoặc chạy gói `.jar` Production) đến khi hiển thị `Started BlueMoonApplication`.
   - Trên máy trạm: chạy `mvn javafx:run` tại `desktop-client/` (hoặc chạy gói Desktop bàn giao).
   - Nếu máy chủ đặt ở địa chỉ LAN khác, khởi chạy với tham số `-Dbluemoon.api=http://<IP_MAY_CHU>:8080`.

### 1.2. Đăng nhập & Đổi mật khẩu bắt buộc (`UC-AAS-001`, `UC-AAS-002`)
1. Ở màn hình đăng nhập, nhập **Tên đăng nhập** và **Mật khẩu** do Quản trị viên cấp:
   - Môi trường triển khai mới (Production): tài khoản khởi tạo duy nhất là `admin` / `Admin@12345` (bắt buộc đổi mật khẩu ở lần đăng nhập đầu tiên).
   - Môi trường đào tạo (`demo-seed.sql`): `admin` / `Admin@12345`, `quanly` / `Demo@12345`, `ketoan` / `Demo@12345`.
2. Với tài khoản mới tạo hoặc vừa đặt lại mật khẩu, hệ thống bắt buộc chuyển sang màn hình **Đổi mật khẩu lần đầu** trước khi mở các tab nghiệp vụ.
3. Mật khẩu mới phải có tối thiểu 8 ký tự, gồm chữ hoa, chữ thường, chữ số và ký tự đặc biệt.

> [!IMPORTANT]
> Sau **5 lần đăng nhập sai liên tiếp**, tài khoản sẽ tự động khóa tạm trong **15 phút** (`BR-AAS-003`). Cán bộ liên hệ `ADMIN` để mở khóa hoặc cấp lại mật khẩu tạm.

---

## 2. Phân quyền & Danh sách Tab Giao diện theo Vai trò (`MainView`)

| Tab trên thanh điều hướng | `ADMIN` | `RESIDENT_MANAGER` | `ACCOUNTANT` |
| :--- | :---: | :---: | :---: |
| **Tài khoản** (`AAS`) | Toàn quyền | — | — |
| **Nhật ký thao tác** (`AAS`) | Tra cứu + Xuất Excel | — | — |
| **Nhân sự** (`HRM`) | Toàn quyền | — | — |
| **Chính sách phí** (`FIN`) | Cấu hình chính sách & đơn giá | — | Quản lý loại khoản thu & xem chính sách |
| **Thu phí & Công nợ** (`FIN`) | Xem & đối soát | — | **Toàn quyền kỳ thu, hóa đơn, thanh toán, sao kê** |
| **Cư dân & căn hộ** (`HOM`) | Chỉ đọc + Xuất | **Toàn quyền** | Chỉ đọc + Xuất (CCCD che `****XXXX`) |
| **Quản lý gửi xe** (`PRK`) | — | **Toàn quyền** (phương tiện, đăng ký, thẻ xe) | — |
| **Báo cáo cư dân** (`UC-REP-003`) | Xem + Xuất Excel/PDF | **Xem + Xuất Excel/PDF** | — |
| **Tra cứu tổng hợp** (`UC-REP-001`) | Đủ 3 khối (Cư trú – Công nợ – Phương tiện) | Cư trú + Phương tiện | Cư trú (che CCCD) + Công nợ |
| **Xuất báo cáo** (`UC-REP-004`) | Toàn bộ mẫu | Mẫu Nhân khẩu & Biến động | Mẫu Tài chính & Công nợ |

---

## 3. Quy trình Vận hành Căn hộ & Cư dân (`RESIDENT_MANAGER`)

### 3.1. Tạo Căn hộ và Ghi nhận Chủ sở hữu / Người thuê (`UC-HOM-001`, `UC-HOM-002`)
1. Mở tab **Cư dân & căn hộ** → chọn mục **Căn hộ** → nhấn **Thêm căn hộ**, nhập mã căn hộ (vd: `A1205`), loại căn hộ (`APARTMENT` / `PENTHOUSE` / `KIOSK`), số tầng và diện tích ($m^2$).
2. Chọn căn hộ trong danh sách → mở mục **Chủ sở hữu / Đại diện thuê** → nhấn **Thêm bên liên quan**, chọn vai trò `OWNER` hoặc `TENANT`, nhập họ tên, số CCCD/CMND, SĐT và ngày hiệu lực.

### 3.2. Lập Hộ gia đình, Thêm Nhân khẩu & Đổi Chủ hộ (`UC-HOM-003`, `UC-HOM-004`, `UC-HOM-005`)
1. Chọn mục **Hộ gia đình** → nhấn **Tạo hộ mới** → chọn căn hộ còn trống (vd: `B1501` trong dữ liệu đào tạo), nhập mã hộ, ngày bắt đầu và thông tin **Chủ hộ**.
2. Để thêm thành viên: mở chi tiết hộ → nhấn **Thêm nhân khẩu** → điền họ tên, ngày sinh, giới tính, số CCCD, quan hệ với chủ hộ, loại cư trú (`PERMANENT_RESIDENCE` / `TEMPORARY_RESIDENCE`) và ngày chuyển đến.
3. Khi cần **Thay đổi chủ hộ**: nhấn **Đổi chủ hộ**, chọn thành viên kế nhiệm, chọn ngày hiệu lực, nhập lý do và cập nhật quan hệ của chủ hộ cũ.
4. Khi nhân khẩu chuyển đi: nhấn **Tách / Rời hộ** và nhập ngày rời đi (chỉ đóng trạng thái cư trú, bảo toàn lịch sử). Nếu đang là chủ hộ, cần **Đổi chủ hộ** trước.

### 3.3. Đăng ký, Gia hạn & Chấm dứt Tạm trú / Tạm vắng (`UC-HOM-006`)
1. Mở hồ sơ nhân khẩu đang cư trú → chọn tab **Tạm trú / Tạm vắng**.
2. Nhấn **Đăng ký tạm trú** (hoặc **Đăng ký tạm vắng**), nhập **Từ ngày / Đến ngày** (tối thiểu **30 ngày**, `BR-HOM-009`, không chồng lấn hồ sơ hiệu lực), số giấy xác nhận / địa chỉ / lý do.
3. Trước khi hết hạn, có thể nhấn **Gia hạn** hoặc **Chấm dứt sớm**.

### 3.4. Lịch sử Biến động & Cảnh báo Hết hạn (`UC-HOM-008`, `UC-HOM-009`)
- **Lịch sử biến động:** Mở mục **Lịch sử nhân khẩu**, lọc theo mã hộ, nhân khẩu, loại sự kiện và khoảng thời gian (dữ liệu bất biến phục vụ đối chiếu Công an phường).
- **Cảnh báo hết hạn:** Hệ thống tự động quét lúc **07:00** mỗi ngày. Cán bộ mở màn hình **Cảnh báo hết hạn**, chọn ngưỡng ngày (mặc định **14 ngày**, tối đa 90 ngày); hồ sơ **Quá hạn (`OVERDUE`)** luôn hiển thị trên cùng.

---

## 4. Quy trình Quản lý Phương tiện & Thẻ xe (`RESIDENT_MANAGER` — Tab `Quản lý gửi xe`)

1. **Tiếp nhận & Phê duyệt đăng ký xe (`UC-PRK-002`):**
   - Mở tab **Quản lý gửi xe** → mục **Đăng ký xe** → tạo yêu cầu mới (chọn hộ gia đình, loại xe `MOTORBIKE` / `CAR` / `BICYCLE`, biển số, nhãn hiệu, ngày hiệu lực).
   - Nhấn **Phê duyệt** (tự động kích hoạt phương tiện tính phí cho phân hệ `FIN`) hoặc **Từ chối** (bắt buộc nhập lý do).
2. **Quản lý danh sách phương tiện (`UC-PRK-001`):**
   - Theo dõi trạng thái xe (`ACTIVE`, `SUSPENDED`, `REVOKED`) và lịch sử thay đổi trạng thái.
   - Khi hộ bán xe hoặc ngừng gửi, cập nhật ngừng hoạt động để kỳ thu phí tháng kế tiếp tự động loại trừ qua `BillableVehicleProvider`.
3. **Cấp phát & Quản lý thẻ xe (`UC-PRK-003`):**
   - Chọn xe đã duyệt → **Cấp thẻ xe** (nhập mã thẻ vật lý).
   - Khi cư dân mất thẻ hoặc trả thẻ, thực hiện **Báo mất / Vô hiệu hóa** hoặc **Thu hồi thẻ**.

---

## 5. Lập & Xuất Báo cáo Nhân khẩu Tháng (`UC-REP-003`, `UC-REP-004`)

### 5.1. Tab `Báo cáo cư dân` (`UC-REP-003`)
1. Chọn **Tháng / Năm** cần tổng hợp (hỗ trợ tái dựng chính xác các tháng quá khứ).
2. Đối chiếu **Thẻ KPI tổng quan**, **Bảng danh sách nhân khẩu cuối kỳ** và **Bảng biến động phát sinh trong tháng**.
3. Nhấn **Xuất Excel (.xlsx)** (đủ 3 sheet: *Tổng hợp*, *Danh sách nhân khẩu*, *Biến động tháng*) hoặc **Xuất PDF (.pdf)** (đã nhúng font Unicode tiếng Việt `DejaVuSans`).

### 5.2. Tab `Xuất báo cáo` (`UC-REP-004`)
1. Chọn loại báo cáo (`RESIDENT_MONTHLY` hoặc `RESIDENT_CHANGES`).
2. Chọn mẫu biểu:
   - `GENERAL`: tự động ẩn cột nhạy cảm (CCCD, SĐT, quê quán) để gửi nội bộ.
   - `RESIDENT_AUTHORITY` / `RESIDENT_CHANGES_AUTHORITY`: giữ đầy đủ thông tin định danh nộp cơ quan chức năng.
3. Chọn định dạng **Excel** hoặc **PDF** và lưu tệp.

---

## 6. Quy trình Kế toán Thu phí & Tra cứu Tổng hợp (`ACCOUNTANT` & `ADMIN`)

1. **Cấu hình chính sách phí (`Chính sách phí`):** `ADMIN` thiết lập đơn giá theo diện tích (`SVC`, `MGMT`), theo loại phương tiện (`PRK` — tách riêng đơn giá ô tô / xe máy / xe đạp) hoặc đóng góp tự nguyện (`DONATE`).
2. **Sinh nghĩa vụ thu & Ghi nhận thanh toán (`Thu phí & Công nợ`):**
   - `ACCOUNTANT` tạo kỳ thu tháng → nhấn **Xem trước & Sinh nghĩa vụ thu** (hệ thống tự động lấy số liệu phương tiện gửi xe hiệu lực từng hộ từ `PRK` và diện tích từ `HOM`).
   - Ghi nhận thanh toán (đủ, thiếu, nhiều lần hoặc thanh toán vượt) và **Xuất sao kê Excel (`.xlsx`)** chi tiết từng dòng phí gửi xe cho hộ.
   - Khi tra cứu cư dân ở tab **Cư dân & căn hộ** hoặc **Tra cứu tổng hợp**, số CCCD luôn được che dạng `****1234`.
3. **Tra cứu tổng hợp (`Tra cứu tổng hợp`):** Nhập mã căn hộ (vd: `A1201`), tên cư dân, biển số xe hoặc số CCCD để xem tức thời các khối dữ liệu thuộc phạm vi quyền hạn.

---

## 7. Xử lý Sự cố Thường gặp (Troubleshooting)

| Thông báo lỗi / Hiện tượng | Nguyên nhân phổ biến | Cách khắc phục |
| :--- | :--- | :--- |
| *"Không thể kết nối máy chủ"* | Backend chưa chạy hoặc sai địa chỉ `BLUEMOON_API`. | Kiểm tra tiến trình Backend đang lắng nghe trên cổng `8080` (hoặc mở lại qua `BlueMoon.exe`) và kiểm tra kết nối mạng LAN. |
| *"Phiên đăng nhập đã hết hạn"* | Token JWT hết hạn hoặc tài khoản vừa đổi mật khẩu / bị khóa. | Đăng nhập lại bằng tài khoản của bạn. |
| *"403 Forbidden / Không có quyền truy cập"* | Tài khoản không thuộc vai trò được phép thao tác chức năng. | Đối chiếu bảng phân quyền tại Mục 2 hoặc liên hệ `ADMIN`. |
| *"Thời hạn tạm trú/tạm vắng tối thiểu 30 ngày"* | Khoảng cách từ `fromDate` đến `toDate` nhỏ hơn 30 ngày (`BR-HOM-009`). | Điều chỉnh ngày kết thúc bảo đảm tối thiểu 30 ngày. |
| *"Số CCCD/CMND đã tồn tại trong hệ thống"* | Nhân khẩu đã có hồ sơ trước đó (trùng HMAC-SHA256). | Tra cứu nhân khẩu hiện có thay vì tạo mới trùng lặp. |
| *"Không thể tách chủ hộ đang hoạt động"* | Nhân khẩu đang giữ vai trò chủ hộ (`BR-HOM-007`). | Thực hiện **Đổi chủ hộ** sang thành viên khác trước khi tách hộ. |
| *"Tài khoản tạm khóa 15 phút"* | Nhập sai mật khẩu 5 lần liên tiếp (`BR-AAS-003`). | Chờ hết 15 phút hoặc liên hệ `ADMIN` mở khóa ngay. |

> **Tài liệu đi kèm trong gói đào tạo Phase 4 (`WBS 4.3`):**
> - Giáo trình & Bài thực hành chi tiết theo vai trò: [bqt-training-curriculum.md](bqt-training-curriculum.md)
> - Checklist sẵn sàng & Biên bản nghiệm thu đào tạo – chuyển giao: [training-handover-checklist.md](training-handover-checklist.md)
