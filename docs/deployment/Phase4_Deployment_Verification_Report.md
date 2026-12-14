# BlueMoon — Báo cáo kiểm thử triển khai Phase 4

**Người phụ trách:** Vitou
**Hạng mục WBS:** Thiết lập môi trường máy chủ Java Backend + MySQL + SSL/Backup & Đóng gói .exe/.jar.
**Ngày ghi nhận:** 15/12/2026 (giờ Việt Nam).
**Căn cứ:** BlueMoon_SRS.docx trong repository và kết quả terminal/ảnh màn hình do người thực hiện cung cấp. Báo cáo không thay thế nghiệm thu trên hạ tầng thực tế.

## 1. Kết quả theo yêu cầu SRS

| Mã | Nội dung | Kết quả tại môi trường kiểm thử |
|---|---|---|
| NFR-SEC-003 | TLS Desktop–Backend và Backend–MySQL; từ chối kết nối không mã hóa; không kết nối Desktop–MySQL | Đạt kiểm thử cục bộ: HTTPS UP, TLS 1.3, HTTP 400; MySQL VERIFY_IDENTITY báo cipher TLS_AES_256_GCM_SHA384, DISABLED bị từ chối 3159. Compose không publish MySQL; desktop dùng API HTTPS. |
| NFR-REL-001 | Backup tự động mỗi ngày, lưu tách khỏi máy chủ CSDL và phục hồi thử định kỳ | Đạt kiểm thử backup theo lịch và một lần phục hồi cô lập. File nằm ngoài volume và repo nhưng cùng máy Windows; chưa nghiệm thu off-host hoặc lịch kiểm thử phục hồi định kỳ. |
| NFR-ENV-001 | Java Desktop Windows 10/11 và MySQL Server | Đạt trên Windows 11, MySQL 8.0.46; chưa thử Windows 10 hoặc máy khác. |
| NFR-DEP-001 | Đóng gói .exe/.jar; cài đặt thử trên máy sạch | Build JAR/EXE thành công; cài và đăng nhập trên máy phát triển thành công. Chưa thử máy Windows sạch không có JDK. |

## 2. Minh chứng kiểm thử

| Hạng mục | Kết quả ghi nhận |
|---|---|
| Backend test trước hoàn thiện | 299 tests, 0 failure, 0 error, 9 skipped |
| Maven clean package cuối | 304 tests, 0 failure, 0 error, 9 skipped (295 thực thi thành công) |
| Java backend release | Manifest thực thi, 75 thư viện, production profile và V10; JAR smoke test H2 cổng 18080 trả UP |
| MySQL production | Phiên kết nối TLS thành công; plaintext bị từ chối |
| Desktop production | Đăng nhập admin và hiển thị dashboard tài khoản trên môi trường cục bộ |
| Backup | 15/12/2026 00:46:40, SQL.GZ 8.131 bytes, kiểm tra checksum thành công; Scheduled Task lần chạy 00:46:55 trả LastTaskResult=0, lịch tiếp theo 02:00 |
| Restore | 15/12/2026 01:00:55, RESTORE CHECKS PASSED trong 19,6 giây; 26/26 bảng; Flyway V1–V10; 1 admin, 4 loại phí; container/volume tạm đã dọn dẹp |
| Desktop build | 15/12/2026 01:15:21 Maven BUILD SUCCESS; không có test desktop tự động; jpackage app-image có runtime và Windows EXE |
| Desktop installer | Cài đặt và đăng nhập thành công theo ảnh màn hình; lần chạy installer lặp trước đó yêu cầu main.msi, sau khi kiểm tra mục Installed apps đã mở ứng dụng thành công. Chưa thử lại quy trình trên máy sạch. |

Bản restore kiểm thử là cơ sở dữ liệu khởi tạo: units, households, residents, vehicles, charges và payments đều 0 dòng; không phải minh chứng phục hồi đầy đủ dữ liệu nghiệp vụ thực tế. Các phép thử bị skip chưa được tính là pass. Kết quả xác nhận bảo mật chi tiết cần được lưu bổ sung bằng lần chạy VerifyProductionSecurity.java ở kiểm tra cuối.

## 3. Sản phẩm đóng gói

| Tệp | Kích thước | SHA-256 (bản đã kiểm thử) |
|---|---:|---|
| dist/backend/BlueMoon-Backend.jar | 60.363.366 bytes | F3015D8EB941825CDE894B1AB9227A21428E781290D22F58026B27F2FEA0E599 |
| dist/desktop/BlueMoon-Desktop-Setup.exe | 41.028.096 bytes | 410F8C7A8AFB31AF50358B3657446CBE9E1129C822E692A9A893D42591268CA9 |

Hai tệp không đưa vào Git. Đối chiếu lại file .sha256 ở dist nếu build lại; hash có thể khác.

## 4. Checklist nghiệm thu và bàn giao

- [x] Cấu hình production, Docker MySQL/Backend, TLS, login cục bộ.
- [x] Backup thủ công và task tự động được kích hoạt thử thành công.
- [x] Phục hồi một bản backup trong môi trường cô lập.
- [x] Đóng gói JAR/EXE và mở ứng dụng đã cài đặt.
- [ ] Chạy lại kiểm tra security/health và đối chiếu hash cuối.
- [ ] Rà soát Git index không có bí mật, commit và PR vào main; review/merge do nhóm quyết định.
- [ ] Kiểm tra cài đặt trên máy Windows sạch; kiểm tra Windows 10 nếu phạm vi nghiệm thu yêu cầu.
- [ ] Triển khai trên máy chủ được chỉ định, hostname/chứng chỉ phù hợp, firewall và chính sách vận hành.
- [ ] Sao lưu tách host có mã hóa, sao lưu khóa an toàn, retention/giám sát lỗi, phục hồi định kỳ với dữ liệu nghiệp vụ kiểm thử phù hợp.

## 5. Kết luận

Đã hoàn thiện và kiểm thử các deliverable triển khai theo mô hình production cục bộ. Sẵn sàng rà soát mã nguồn và gửi PR sau kiểm tra cuối. Chưa khẳng định đạt toàn bộ tiêu chí nghiệm thu production thực tế; các mục còn mở cần phối hợp với nhóm vận hành. Hướng dẫn chi tiết tại [Phase4_Production_Deployment_Guide.md](Phase4_Production_Deployment_Guide.md).
