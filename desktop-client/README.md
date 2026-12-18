# BlueMoon Desktop Client (JavaFX 21)

Ứng dụng giao diện máy tính để bàn dành cho nhân sự Ban quản trị chung cư BlueMoon, bao phủ các chức năng xác thực, quản trị tài khoản và nhật ký thao tác (`AAS`), hồ sơ nhân sự và danh mục (`HRM`), loại khoản thu và chính sách tính phí (`FIN`), quản lý căn hộ, hộ gia đình và nhân khẩu (`HOM`), cùng tra cứu tổng hợp liên phân hệ (`REP`).

Ứng dụng giao tiếp hoàn toàn qua REST API của Backend bằng chuẩn JSON + Bearer JWT, không kết nối trực tiếp tới cơ sở dữ liệu.

---

## Khởi chạy

- **Chạy nhanh 1-Click trên Windows:** Nháy đúp `BlueMoon.exe` ở thư mục gốc dự án để màn hình khởi tạo tự bật Backend (kèm dữ liệu mẫu `demo-seed.sql`) và mở thẳng cửa sổ JavaFX Desktop Client.
- **Chạy tách rời khi phát triển:**
  1. Khởi động Backend ở cổng `8080` (qua `run-backend.bat` tại thư mục gốc hoặc `mvn spring-boot:run` trong `backend/`).
  2. Chạy ứng dụng JavaFX (`run-desktop.bat` hoặc lệnh dưới):

```powershell
cd desktop-client
mvn javafx:run
```

Để trỏ sang máy chủ Backend khác địa chỉ mặc định `http://localhost:8080`, truyền thuộc tính JVM hoặc biến môi trường:

```powershell
mvn javafx:run -Dbluemoon.api=http://192.168.1.10:8080
```

Kiểm tra biên dịch mã nguồn:

```powershell
mvn clean test-compile
```

---

## Tài khoản đăng nhập và phân quyền giao diện

Trên môi trường mới khởi tạo, đăng nhập lần đầu bằng tài khoản quản trị mặc định `admin` / `Admin@12345`. Hệ thống sẽ yêu cầu đổi mật khẩu ngay sau khi xác thực thành công. Các tài khoản nghiệp vụ khác (`RESIDENT_MANAGER`, `ACCOUNTANT`) do `ADMIN` tạo trong thẻ **Tài khoản** và cũng phải đổi mật khẩu tạm ở lần đăng nhập đầu tiên.

Các thẻ chức năng và nút thao tác trên màn hình chính được hiển thị tương ứng với vai trò trong phiên đăng nhập:

| Vai trò | Khu vực hiển thị và quyền thao tác trên giao diện |
| :--- | :--- |
| `ADMIN` | Thẻ **Tài khoản**, thẻ **Nhật ký thao tác**, thẻ **Nhân sự**, thẻ **Chính sách phí**, thẻ **Thu phí & Công nợ**, thẻ **Cư dân & căn hộ** (chỉ xem/xuất 3 tab Căn hộ, Hộ gia đình, Nhân khẩu), thẻ **Báo cáo cư dân** (`UC-REP-003`, `UC-REP-004`) và thẻ **Tra cứu tổng hợp** (xem đủ 3 khối Cư trú, Công nợ, Phương tiện). |
| `RESIDENT_MANAGER` | Thẻ **Cư dân & căn hộ** (đầy đủ 5 tab: Căn hộ & Chủ sở hữu/Thuê, Hộ gia đình & Chủ hộ, Nhân khẩu & Tạm trú/Tạm vắng, Lịch sử biến động `UC-HOM-008` kèm nút xuất biến động tháng, Cảnh báo hết hạn `UC-HOM-009`), thẻ **Báo cáo cư dân** (`UC-REP-003`, xuất Excel/PDF `UC-REP-004`) và thẻ **Tra cứu tổng hợp** (hiển thị Cư trú + Phương tiện). |
| `ACCOUNTANT` | Thẻ **Chính sách phí** (quản lý loại khoản thu, xem chính sách), thẻ **Cư dân & căn hộ** (chỉ xem/xuất 3 tab Căn hộ, Hộ gia đình, Nhân khẩu; che CCCD `****1234`) và thẻ **Tra cứu tổng hợp** (hiển thị Cư trú che CCCD + Công nợ). |
