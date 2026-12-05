# BlueMoon Desktop Client (JavaFX 21)

Ứng dụng giao diện máy tính để bàn dành cho nhân sự Ban quản trị chung cư BlueMoon, bao phủ các chức năng xác thực và hồ sơ cá nhân (`AAS`), quản trị tài khoản (`AAS`), hồ sơ nhân sự và danh mục (`HRM`), cùng quản lý căn hộ, hộ gia đình và nhân khẩu (`HOM`).

Ứng dụng giao tiếp hoàn toàn qua REST API của Backend bằng chuẩn JSON + Bearer JWT, không kết nối trực tiếp tới cơ sở dữ liệu.

---

## Khởi chạy

1. Khởi động Backend ở cổng `8080` (qua `run-backend.bat` tại thư mục gốc hoặc `mvn spring-boot:run` trong `backend/`).
2. Chạy ứng dụng JavaFX:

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
| `ADMIN` | Thẻ **Tài khoản**, thẻ **Nhật ký thao tác** (tra cứu, lọc, xuất Excel), thẻ **Nhân sự**, thẻ **Chính sách phí** (tạo và kết thúc hiệu lực chính sách tính phí), thẻ **Cư dân & căn hộ** (chỉ tra cứu và xuất Excel). |
| `RESIDENT_MANAGER` | Thẻ **Cư dân & căn hộ** với đầy đủ thao tác thêm, cập nhật, ngừng sử dụng căn hộ, quản lý hộ gia đình, đổi chủ hộ, quản lý nhân khẩu và xuất Excel. |
| `ACCOUNTANT` | Thẻ **Chính sách phí** (quản lý danh mục loại khoản thu và xem lịch sử chính sách tính phí), thẻ **Cư dân & căn hộ** ở chế độ tra cứu và xuất Excel (số CCCD/CMND hiển thị dạng che `****1234`). |
