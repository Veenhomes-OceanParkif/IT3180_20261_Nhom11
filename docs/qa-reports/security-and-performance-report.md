# Báo cáo Đánh giá An toàn thông tin và Tối ưu Hiệu năng (WBS 4.1)

- **Phạm vi:** WBS `4.1.1` (Đánh giá an toàn thông tin & Pentest: OWASP, TLS, RBAC, AES-GCM) và WBS `4.1.2` (Tối ưu tải cơ sở dữ liệu & tốc độ API: `<= 50 CCU`, SLA `< 1s / < 2s / < 5s`).
- **Mốc mã nguồn kiểm thử:** `v2.0.0` (`ce7feb1`) cộng bản vá tối ưu giao dịch và connection pool (`UnifiedSearchService`, `AuditLogQueryService`, `application.yml`).
- **Môi trường đo thực tế:** `bluemoon-backend-1.0.0-SNAPSHOT.jar` (Java 21 LTS, Spring Boot 3.3.5, Tomcat nhúng, H2 chế độ tương thích MySQL kèm `demo-seed.sql`, cổng `18081`, máy cục bộ Windows).

---

## 1. Kết quả kiểm thử an toàn thông tin (WBS 4.1.1)

Toàn bộ 7 nhóm kiểm thử bảo mật tự động đối chiếu theo OWASP Top 10 và yêu cầu phi chức năng SRS (`NFR-SEC-001..004`, `BR-AAS-001..006`) đều đạt:

| Mã | Nhóm kiểm thử | Hạng mục kiểm chứng | Kết quả | Bằng chứng đo thực tế |
| :--- | :--- | :--- | :--- | :--- |
| `SEC-01` | OWASP A01 | Truy cập API nghiệp vụ (`/api/v1/hom/units`) không đính kèm JWT | **Đạt** | Trả `HTTP 401 Unauthorized` |
| `SEC-02` | OWASP A07 | Giả mạo chữ ký JWT và tấn công hạ cấp thuật toán `alg: none` | **Đạt** | `tampered = HTTP 401`, `alg:none = HTTP 401` |
| `SEC-03` | OWASP A01 | Ma trận chống leo thang đặc quyền chéo vai trò trên 7 endpoint (`ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT`) | **Đạt** | 7/7 trường hợp trái quyền trả `HTTP 403 Forbidden` và tự ghi `ACCESS_DENIED` |
| `SEC-04` | OWASP A02 | Bảo vệ dữ liệu nhạy cảm: che CCCD với `ACCOUNTANT`, không rò `passwordHash` hoặc `nationalIdEnc` | **Đạt** | `GET /api/v1/rep/unified-search?query=001085001201` trả `****1201`, không xuất hiện CCCD gốc, `passwordHash` hay `nationalIdEnc` |
| `SEC-05` | OWASP A03 | Tiêm mã SQLi và XSS (`' OR '1'='1`, `admin' --`, `%'; DROP TABLE units; --`, `<script>alert(1)</script>`) vào Login, HOM, REP | **Đạt** | Không bypass xác thực (`401`), không sinh lỗi `500`, không rò thông báo lỗi SQL/stacktrace |
| `SEC-06` | OWASP A07 | Chống dò tài khoản (User Enumeration) và khóa tạm 15 phút sau 5 lần sai (`BR-AAS-003`) | **Đạt** | Thông báo `401` đồng nhất giữa tài khoản tồn tại và không tồn tại; chuỗi mã 5 lần sai `[401, 401, 401, 401, 423]` |
| `SEC-07` | OWASP A09 | Tính bất biến của Nhật ký thao tác (`audit_logs`) và HTTP Security Headers | **Đạt** | `DELETE /api/v1/admin/audit-logs/1` trả `HTTP 405`; có đủ `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Cache-Control: no-cache, no-store, max-age=0, must-revalidate` |

### Khuyến nghị cứng hóa khi đưa lên máy chủ Production (`WBS 4.2.2`)
1. Bắt buộc thay toàn bộ khóa mặc định (`JWT_SECRET`, `NATIONAL_ID_AES_KEY`, `NATIONAL_ID_HMAC_KEY`) qua biến môi trường.
2. Đặt Nginx reverse proxy phía trước Backend để bật TLS 1.2/1.3 (HTTPS) và thêm `Strict-Transport-Security` (HSTS).
3. Giới hạn tần suất đăng nhập theo địa chỉ IP (`limit_req_zone` ở Nginx) để bổ sung lớp chống dò mật khẩu dàn trải song song với cơ chế khóa theo `username`.

---

## 2. Phát hiện điểm nghẽn và tối ưu tải 50 CCU (WBS 4.1.2)

### 2.1. Hai điểm nghẽn phát hiện khi chạy tải thực tế 50 CCU
Trong lần chạy benchmark đầu tiên ở mức 50 người dùng đồng thời (`50 CCU`), kiểm thử tải đã phát hiện **2 lỗi connection pool deadlock** thực tế:

1. **Deadlock trên `GET /api/v1/rep/unified-search`:** `UnifiedSearchService.search()` mở `@Transactional(readOnly = true)` bao ngoài, trong khi `ParkingSummaryQueryProviderImpl` mở `@Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)`. Với cấu hình HikariCP mặc định `maximum-pool-size = 10`, 10 luồng đồng thời chiếm toàn bộ 10 kết nối ở tầng ngoài rồi cùng chờ kết nối thứ 2 ở tầng trong, gây treo `30.000 ms` (`SQLTransientConnectionException`).
2. **Deadlock trên `GET /api/v1/admin/audit-logs/export`:** `AuditLogQueryService.exportAuditLogsExcel()` mở `@Transactional` bao ngoài suốt quá trình truy vấn và dựng tệp `.xlsx`, sau đó gọi `auditLogger.log()` dùng `Propagation.REQUIRES_NEW`. Ở 50 CCU, `30/100` yêu cầu bị timeout sau `10.000 ms` (`P95 = 10.592 ms`, thông lượng tụt còn `9,3 req/s`).

### 2.2. Các thay đổi tối ưu đã áp dụng
1. **Gỡ transaction bao ngoài các phương thức điều phối:**
   - Bỏ `@Transactional(readOnly = true)` ở `UnifiedSearchService.search()` để mỗi provider (`HOM`, `FIN`, `PRK`) tự mượn và trả kết nối ngắn hạn độc lập.
   - Bỏ `@Transactional` ở `AuditLogQueryService.exportAuditLogsExcel()` để `searchAuditLogs()` giải phóng kết nối trước khi dựng tệp Excel và trước khi `auditLogger.log()` ghi bản ghi `AUDIT_LOG_EXPORTED`.
2. **Tắt OSIV và điều chỉnh HikariCP cho tải 50 CCU (`backend/src/main/resources/application.yml`):**
   - Đặt `spring.jpa.open-in-view: false` để kết nối không bị giữ trong suốt vòng đời render HTTP JSON.
   - Cấu hình `maximum-pool-size: 30`, `minimum-idle: 10`, `connection-timeout: 10000` (cho phép ghi đè qua biến môi trường `DB_POOL_*`).

### 2.3. Số liệu đo tải 50 CCU sau tối ưu (tổng 1.600 yêu cầu, 0 lỗi)

| Nhóm SLA | Kịch bản / Endpoint | CCU | Tổng req | Lỗi | Thông lượng (req/s) | Avg (ms) | P95 (ms) | Max (ms) | Đánh giá SLA |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `< 1.000 ms` | Danh sách căn hộ (`GET /api/v1/hom/units`) | 50 | 200 | 0 | 469,6 | 69,0 | **111,3** | 131,8 | **Đạt** |
| `< 1.000 ms` | Danh sách chính sách phí (`GET /api/v1/fin/fee-policies`) | 50 | 200 | 0 | 604,3 | 46,2 | **76,9** | 105,2 | **Đạt** |
| `< 1.000 ms` | Danh sách phương tiện (`GET /api/v1/prk/vehicles`) | 50 | 200 | 0 | 626,0 | 38,6 | **62,7** | 77,8 | **Đạt** |
| `< 2.000 ms` | Tra cứu tổng hợp theo UnitCode (`GET /api/v1/rep/unified-search`) | 50 | 200 | 0 | 517,2 | 54,6 | **87,1** | 110,6 | **Đạt** |
| `< 2.000 ms` | Tra cứu tổng hợp theo CCCD mã hóa (`GET /api/v1/rep/unified-search`) | 50 | 200 | 0 | 558,6 | 51,4 | **83,1** | 108,3 | **Đạt** |
| `< 2.000 ms` | Tổng hợp công nợ (`GET /api/v1/fin/debts/summary`) | 50 | 200 | 0 | 596,4 | 43,9 | **75,2** | 99,7 | **Đạt** |
| `< 2.000 ms` | Báo cáo nhân khẩu tháng (`GET /api/v1/rep/resident-reports`) | 50 | 200 | 0 | 652,3 | 42,2 | **69,6** | 95,0 | **Đạt** |
| `< 5.000 ms` | Xuất Excel danh sách căn hộ (`GET /api/v1/hom/units/export`) | 50 | 100 | 0 | 508,3 | 41,6 | **63,3** | 68,9 | **Đạt** |
| `< 5.000 ms` | Xuất Excel Nhật ký thao tác (`GET /api/v1/admin/audit-logs/export`) | 50 | 100 | 0 | 441,0 | 50,4 | **84,6** | 114,6 | **Đạt** |

So sánh trước và sau tối ưu tại 2 điểm nghẽn chính:
- `GET /api/v1/rep/unified-search`: từ **timeout `30.000 ms` (deadlock)** xuống **P95 = `87,1 ms`** (`0` lỗi).
- `GET /api/v1/admin/audit-logs/export`: từ **P95 = `10.592 ms` (`30%` lỗi, `9,3 req/s`)** xuống **P95 = `84,6 ms` (`0%` lỗi, `441,0 req/s`)**.

---

## 3. Kiểm chứng hồi quy sau tối ưu
- Toàn bộ **299/299** bài kiểm thử tự động Backend (`mvn package`, bao gồm 31 test biên/tranh chấp mới) đều đạt (`0` lỗi; `9` test MySQL migration được bỏ qua tự động khi không bật dịch vụ MySQL cục bộ).
- Desktop Client (`mvn clean test-compile`): biên dịch thành công **26 tệp nguồn**.
- E2E `pytest`: **11/11 kịch bản đạt** trên tiến trình JAR đóng gói.
