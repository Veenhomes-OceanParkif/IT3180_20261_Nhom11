# BlueMoon — Hướng dẫn triển khai và vận hành Phase 4

**Phạm vi:** Công việc Vitou — thiết lập môi trường máy chủ Java Backend + MySQL + SSL/Backup và đóng gói .exe/.jar.
**Môi trường đã kiểm thử:** Windows 11, Docker Desktop, JDK 21, Maven, WiX 3.14.1; triển khai mô phỏng production trên máy cục bộ. Không phải biên bản nghiệm thu máy chủ production từ xa.

## 1. Kiến trúc triển khai

```text
BlueMoon Desktop (.exe, JavaFX + Java runtime)
       | HTTPS / TLS, kiểm tra CA và tên máy chủ
       v
127.0.0.1:8443 — Spring Boot (profile production)
       | Docker network; JDBC MySQL, sslMode=VERIFY_IDENTITY
       v
mysql:3306 — MySQL 8.0 — volume mysql_data
       |
       +-- Backup SQL.GZ + SHA-256 -> thư mục Windows ngoài repository
```

MySQL không công bố cổng ra host trong Compose production. Client desktop không kết nối trực tiếp MySQL. Backend chỉ lắng nghe cổng được công bố trên loopback của host. Profile dev/prod cũ và quy trình demo H2 không bị thay thế.

## 2. Điều kiện và vị trí mã nguồn

- JDK 21 (java, keytool, jpackage), Maven, Git for Windows hoặc OpenSSL, Docker Desktop chạy Linux containers. WiX 3.14.1 cần cho việc tạo bộ cài EXE; người dùng cuối không cần cài Maven, WiX hoặc JDK riêng.
- Chạy lệnh PowerShell tại repo gốc hoặc `infra/docker` như chỉ dẫn.
- `backend/src/main/resources/application-production.yml`: cấu hình production, Flyway validate, JPA validate, TLS, không demo seed.
- `backend/Dockerfile.production`, `backend/.dockerignore`: tạo image backend, giới hạn file vào build context.
- `backend/src/main/java/com/bluemoon/aas/security/`: kiểm tra cấu hình bảo mật production.
- `infra/docker/compose.production.yml`, `compose.production.tls.yml`: cấu hình container, volume, mạng và TLS.
- `infra/docker/*.ps1`: script khởi tạo biến môi trường, TLS, backup/restore, đóng gói; hai chương trình Java VerifyHttps và VerifyProductionSecurity dùng kiểm tra kết nối.
- `desktop-client/src/main/java/com/bluemoon/desktop/DesktopLauncher.java`: entry point của bộ cài; mặc định HTTPS localhost, dùng truststore chứa CA công khai.
- `dist/backend/`, `dist/desktop/`: sản phẩm build cục bộ, không commit.

## 3. Thiết lập mới (chỉ dành cho môi trường chưa có dữ liệu)

Từ thư mục gốc repository:

```powershell
cd infra/docker
powershell -ExecutionPolicy Bypass -File .\init-production-env.ps1
powershell -ExecutionPolicy Bypass -File .\protect-production-secrets.ps1
docker compose --env-file .env.production.local -f compose.production.yml up -d mysql
```

Chờ MySQL healthy bằng `docker compose --env-file .env.production.local -f compose.production.yml ps`. Nếu MySQL chưa sẵn sàng, không tiếp tục khởi tạo TLS.

```powershell
powershell -ExecutionPolicy Bypass -File .\init-production-tls.ps1
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml --profile backend up -d --build
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml --profile backend ps
```

Đọc mật khẩu bootstrap từ file môi trường trên máy cục bộ, đăng nhập lần đầu rồi thay mật khẩu admin. Không đưa mật khẩu vào tài liệu, ảnh chụp, commit hoặc trao đổi nhóm. Nếu đã có dữ liệu, giữ nguyên file môi trường, khóa mã hóa và volume; không tái tạo chúng. Không dùng `docker compose down -v` trên môi trường đang vận hành.

## 4. Khởi động và kiểm tra lại môi trường đã thiết lập

Từ `infra/docker`:

```powershell
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml --profile backend up -d
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml --profile backend ps
java "-Djavax.net.ssl.trustStore=production-tls/desktop/desktop-truststore.p12" "-Djavax.net.ssl.trustStorePassword=changeit" VerifyHttps.java
java "-Djavax.net.ssl.trustStore=production-tls/desktop/desktop-truststore.p12" "-Djavax.net.ssl.trustStorePassword=changeit" VerifyProductionSecurity.java
```

Kiểm tra MySQL qua TLS (không in mật khẩu):

```powershell
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --protocol=TCP -h mysql --ssl-mode=VERIFY_IDENTITY --ssl-ca=/var/lib/mysql/bluemoon-ca.pem -u $MYSQL_USER $MYSQL_DATABASE -e status'
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --protocol=TCP -h mysql --ssl-mode=DISABLED -u $MYSQL_USER $MYSQL_DATABASE -e status'
```

Lệnh cuối phải bị từ chối (ERROR 3159); đây là kiểm thử âm, không phải lỗi cần tắt TLS. Mật khẩu `changeit` chỉ mở truststore CA công khai phía desktop, không phải mật khẩu admin hoặc khóa riêng TLS.

## 5. Sao lưu và phục hồi

```powershell
powershell -ExecutionPolicy Bypass -File .\backup-production-mysql.ps1
# Chỉ đăng ký một lần nếu task chưa tồn tại:
powershell -ExecutionPolicy Bypass -File .\register-production-backup.ps1
Get-ScheduledTaskInfo -TaskName "BlueMoon-Production-MySQL-Daily-Backup" |
    Select-Object LastRunTime,LastTaskResult,NextRunTime
powershell -ExecutionPolicy Bypass -File .\test-production-restore.ps1
```

- Mặc định lưu tại `%LOCALAPPDATA%\BlueMoon\Backups`, ngoài repo và volume MySQL. Định dạng SQL.GZ kèm SHA256; đọc backup.log và restore-test.log. GZip không phải mã hóa dữ liệu.
- Task chạy 02:00 giờ Windows theo tài khoản đăng nhập; Docker Desktop và MySQL phải hoạt động. Kết quả 0 của task kiểm tra đã xác nhận, không bảo đảm các lần chạy tương lai. Cần theo dõi thực tế, dung lượng, chính sách lưu giữ, và định kỳ chạy phục hồi thử.
- Script phục hồi sử dụng container/volume tạm riêng, kiểm tra checksum, schema, Flyway, bảng và dữ liệu khởi tạo; không ghi đè database production. Chỉ dùng bản script đã sửa và kiểm thử trên Windows, không thay thế bằng ZIP Step7 cũ.
- Khi triển khai thực tế: lưu bản sao trên máy/thiết bị độc lập được bảo vệ và mã hóa; sao lưu bí mật môi trường, khóa AES/HMAC và vật liệu TLS bằng quy trình quản lý khóa riêng. Khôi phục SQL không tự khôi phục các bí mật này. Thử khôi phục dữ liệu nghiệp vụ và khả năng đọc dữ liệu đã mã hóa trước nghiệm thu. Không chia sẻ dump dữ liệu cư dân.

## 6. Đóng gói và cài đặt ứng dụng

```powershell
powershell -ExecutionPolicy Bypass -File .\package-production-backend.ps1
powershell -ExecutionPolicy Bypass -File .\package-production-desktop.ps1
Get-ChildItem ..\..\dist\backend, ..\..\dist\desktop
```

Backend JAR có Spring Boot launcher và thư viện; script smoke test chạy JAR thực tế với H2 cô lập trên cổng 18080. Môi trường thật dùng MySQL và profile production qua Compose ở mục 3–4. Desktop EXE được tạo bằng jpackage và WiX 3.14.1, có Java runtime và CA công khai.

Cài đặt bằng `Start-Process "..\..\dist\desktop\BlueMoon-Desktop-Setup.exe"`. Chỉ chạy một phiên installer, chờ hoàn tất, mở BlueMoon từ Start menu rồi đăng nhập admin bằng mật khẩu đã đổi. Nếu Windows Installer yêu cầu main.msi sau khi chạy lặp, hủy cửa sổ và kiểm tra Installed apps trước khi thử lại. Bộ cài nội bộ chưa ký số. Không tắt cơ chế bảo vệ Windows.

Khi đổi endpoint production, cấu hình `BLUEMOON_API` hoặc Java property `bluemoon.api` với URL HTTPS và xây lại bộ cài với CA đúng. Chứng chỉ hiện tại chỉ dành cho localhost và mysql nội bộ, không phù hợp hostname máy chủ từ xa. Lập kế hoạch gia hạn CA/chứng chỉ và phân phối truststore mới trước ngày hết hạn.

## 7. Dừng an toàn

```powershell
docker compose --env-file .env.production.local -f compose.production.yml -f compose.production.tls.yml --profile backend stop
```

Giữ volume để lần khởi động sau còn dữ liệu. Không xóa Docker volume, khóa hoặc file môi trường. Nếu cần khôi phục production thật, phải có phê duyệt, xác định RPO/RTO, dừng ghi dữ liệu, sao lưu hiện trạng, phục hồi vào môi trường cô lập và xác nhận trước khi chuyển dịch vụ.

## 8. Bàn giao

Chỉ commit mã nguồn, script, cấu hình mẫu không có bí mật và tài liệu. Không commit .env.production.local, production-tls, backups, dist, target, log, private key, database dump hay mật khẩu. Đối chiếu danh sách file staged trước commit; dùng nhánh feature và PR vào main. Chia sẻ bộ cài qua kênh bàn giao riêng nếu nhóm cần. Tài liệu kết quả kiểm thử: [Phase4_Deployment_Verification_Report.md](Phase4_Deployment_Verification_Report.md).
