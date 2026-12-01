# BlueMoon Desktop (JavaFX 21)

Giao diện Java Desktop cho Sprint 1: AAS (tài khoản), HOM (căn hộ/hộ gia đình/nhân khẩu), HRM (nhân sự + danh mục).
Chỉ gọi Backend REST API, không nối trực tiếp CSDL.

## Chạy
1. Chạy backend (cổng 8080): `run-backend.bat` hoặc `mvn spring-boot:run` trong `backend`.
2. Trong thư mục này: `mvn javafx:run`
3. Đổi địa chỉ backend: `mvn javafx:run -Dbluemoon.api=http://host:8080` hoặc biến môi trường `BLUEMOON_API`.

Tài khoản mặc định: admin / Admin@12345 · quanly1 / Default@123 · ketoan1 / Default@123
(tài khoản mới hoặc vừa reset sẽ bị bắt đổi mật khẩu khi đăng nhập).

## Phân quyền hiển thị
- ADMIN: Tài khoản, Nhân sự, Cư dân & căn hộ
- RESIDENT_MANAGER: Cư dân & căn hộ
- ACCOUNTANT: Cư dân & căn hộ (chỉ xem, ẩn nút ghi)
