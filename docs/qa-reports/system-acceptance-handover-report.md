# Hồ sơ Bàn giao Hệ thống và Biên bản Nghiệm thu Chính thức (WBS 4.3.3 — Milestone 3)

- **Dự án:** Hệ thống Quản lý Chung cư BlueMoon (`IT3180 – Học kỳ 20261, Nhóm 11`)
- **Hạng mục WBS:** `4.3.3` — Bàn giao hệ thống & Ký biên bản nghiệm thu (`Milestone 3`)
- **Người phụ trách:** Mai Hoàng Sơn (Trưởng nhóm dự án)
- **Phiên bản nghiệm thu:** `v2.0.1` + Gói hoàn thiện Giai đoạn 4 (`Phase 4: Deployment, Data Migration, User Manual & BQT Training`)

---

## 1. Tổng hợp phạm vi nghiệm thu (30/30 Use Cases theo SRS v1.0)

| Phân hệ | Mã Use Case | Phạm vi chức năng đã bàn giao | Mốc phát hành | Trạng thái |
| :--- | :--- | :--- | :---: | :---: |
| **AAS** | `UC-AAS-001` .. `UC-AAS-004` | Đăng nhập JWT HS512, khóa tạm 15 phút sau 5 lần sai, buộc đổi mật khẩu lần đầu, hồ sơ cá nhân, quản trị tài khoản RBAC 3 vai trò (`ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT`), tra cứu và xuất Excel Nhật ký thao tác bất biến (`audit_logs`). | `v0.1.0`, `v1.0.0`, `v2.0.1` | Đạt |
| **HOM** | `UC-HOM-001` .. `UC-HOM-009` | Căn hộ (`APARTMENT`, `PENTHOUSE`, `KIOSK`), chủ sở hữu/đại diện thuê (`UnitParty`), hộ gia đình, đổi chủ hộ có lịch sử, nhân khẩu, tạm trú/tạm vắng, tra cứu che CCCD theo vai trò (AES-256-GCM + HMAC-SHA256), lịch sử biến động và cảnh báo hết hạn. | `v0.1.0`, `v1.0.0` | Đạt |
| **HRM** | `UC-HRM-001` | Danh mục bộ phận, chức danh, hồ sơ nhân sự vận hành và ràng buộc liên kết 1-1 với tài khoản `AAS`. | `v0.1.0` | Đạt |
| **FIN** | `UC-FIN-001` .. `UC-FIN-008` | Loại khoản thu, chính sách tính phí theo phiên bản chống chồng lấn (`BR-FIN-005`), kỳ thu định kỳ & đợt đóng góp tự nguyện, sinh nghĩa vụ thu kèm snapshot và phí gửi xe theo phương tiện (`LC1`), ghi nhận/hủy thanh toán (`VOIDED`), khóa lạc quan (`BR-FIN-013`), theo dõi công nợ và xuất bảng kê/thông báo thu phí (PDF/Excel). | `v1.0.0`, `v2.0.0` | Đạt |
| **PRK** | `UC-PRK-001` .. `UC-PRK-004` | Quản lý phương tiện nội bộ, phê duyệt/từ chối đăng ký xe, cấp phát/thu hồi/báo mất thẻ xe, lịch sử trạng thái và cung cấp danh sách xe tính phí cho `FIN` (`BillableVehicleProvider`). | `v2.0.0` | Đạt |
| **REP** | `UC-REP-001` .. `UC-REP-004` | Thống kê thu phí & đóng góp theo kỳ/đợt (CSV), tra cứu tổng hợp liên phân hệ (`HOM + FIN + PRK`) theo phân quyền, báo cáo nhân khẩu & biến động theo tháng, xuất báo cáo theo biểu mẫu Excel/PDF. | `v1.0.0`, `v2.0.0`, `v2.0.1` | Đạt |

---

## 2. Danh mục sản phẩm bàn giao (Deliverables)

| STT | Hạng mục bàn giao | Vị trí trong kho mã nguồn | Ghi chú xác minh |
| :---: | :--- | :--- | :--- |
| 1 | Mã nguồn Spring Boot Backend (Java 21, Flyway `V1`–`V10`) | `backend/` | `280` tệp nguồn, `52` tệp kiểm thử; `ProductionSecurityGuard` chặn khởi động Production nếu dùng khóa mặc định |
| 2 | Mã nguồn JavaFX 21 Desktop Client | `desktop-client/` | `27` tệp nguồn biên dịch sạch, hỗ trợ đầy đủ 3 vai trò và `DesktopLauncher` phục vụ đóng gói `jpackage` |
| 3 | Trình khởi chạy 1-click & dữ liệu mẫu tự động nạp | `BlueMoon.exe`, `launcher/`, `backend/src/main/resources/db/demo/demo-seed.sql` | Khởi chạy tự động Backend + Desktop Client, không gán cứng khóa chính `id`, hỗ trợ nhập thêm dữ liệu mới không trùng `AUTO_INCREMENT` |
| 4 | Công cụ di chuyển & làm sạch dữ liệu cư dân (`WBS 4.2.1`) | `infra/scripts/hom-migration/` | Pipeline Python kèm bộ kiểm thử chuẩn hóa, kiểm tra định dạng và sinh SQL |
| 5 | Hạ tầng Production Docker, MySQL 8.0, TLS, Backup/Restore & đóng gói `.exe`/`.jar` (`WBS 4.2.2`) | `backend/Dockerfile.production`, `infra/docker/compose.production*.yml`, `infra/docker/*.ps1`, [production-deployment-guide.md](../deployment/production-deployment-guide.md), [deployment-verification-report.md](../deployment/deployment-verification-report.md) | Đã có kịch bản tự động tạo chứng chỉ TLS, sao lưu/khôi phục MySQL và đóng gói bộ cài Windows |
| 6 | Báo cáo kiểm thử bảo mật OWASP & tối ưu hiệu năng 50 CCU (`WBS 4.1`) | [security-and-performance-report.md](security-and-performance-report.md) | 7/7 hạng mục OWASP đạt; 1.600 requests ở 50 CCU đạt 0% lỗi và đạt toàn bộ SLA `< 1s / < 2s / < 5s` |
| 7 | Tài liệu hướng dẫn sử dụng & đào tạo cán bộ BQT (`WBS 4.3.1`, `4.3.2`) | [bluemoon-user-manual.md](../user-guides/bluemoon-user-manual.md), [bqt-operations-training-guide.md](../user-guides/bqt-operations-training-guide.md), [bqt-training-curriculum.md](../user-guides/bqt-training-curriculum.md), [training-handover-checklist.md](../user-guides/training-handover-checklist.md) | Phủ đầy đủ quy trình vận hành cho `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` |
| 8 | Tài liệu đặc tả, kiến trúc & quản lý dự án | [docs/README.md](../README.md), [interview-minutes-hom.md](../requirements/interview-minutes-hom.md), `docs/api-specs/`, `docs/architecture/` | Đồng bộ 100% đặc tả API, thiết kế kiến trúc và hồ sơ SRS/WBS bàn giao |

---

## 3. Lịch sử các mốc phát hành (Release Tags)

- **`v0.1.0`** (`7fc5d69`): Kết thúc Sprint 1 (`Milestone 1`) — `AAS`, `HOM` cốt lõi, `HRM`, Desktop Client Sprint 1.
- **`v1.0.0`** (`2e28a69`): Kết thúc Sprint 2 (`Release v1.0`, `WBS 3.3.3`) — Hoàn thiện `AAS-004`, `HOM-002/004/007/008/009`, `FIN-001..008`, `REP-001..002`.
- **`v2.0.0`** (`ce7feb1`): Kết thúc Sprint 3 (`Milestone 2`, `WBS 3.5.4`) — Hoàn thiện `PRK-001..004`, tích hợp phí xe `FIN`/`PRK`, `REP-003..004`.
- **`v2.0.1`** (`285e9cf`): Giai đoạn 4 (`WBS 4.1`) — Tối ưu kết nối HikariCP cho 50 CCU, bổ sung 31 test biên/tranh chấp và báo cáo bảo mật/hiệu năng.

---

## 4. Mẫu Biên bản Bàn giao Hệ thống và Nghiệm thu Dự án (Milestone 3)

```text
CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM
Độc lập - Tự do - Hạnh phúc
----------------------------------------

BIÊN BẢN BÀN GIAO HỆ THỐNG VÀ NGHIỆM THU DỰ ÁN (MILESTONE 3)
Dự án: Hệ thống Quản lý Chung cư BlueMoon (IT3180 – Nhóm 11)
Hạng mục WBS: 4.3.3 — Bàn giao hệ thống & Ký biên bản nghiệm thu

Thời gian: ...... giờ ......, ngày ...... tháng ...... năm 2026
Địa điểm: Văn phòng Ban Quản Trị Chung cư BlueMoon

I. THÀNH PHẦN THAM DỰ
1. Bên bàn giao — Nhóm phát triển (IT3180 - Nhóm 11):
   - Ông Mai Hoàng Sơn   – Trưởng nhóm (AAS, FIN-002, REP-002, WBS 4.1, 4.3.3)
   - Ông Đỗ Xuân Mạnh    – Thành viên (HRM, Desktop Client, FIN-008, REP-004, WBS 4.3.1)
   - Ông Hoàng Đức Doanh – Thành viên (SRS, HOM, REP-003, WBS 4.3.2)
   - Ông Phong           – Thành viên (HOM, WBS 4.2.1)
   - Ông Bình            – Thành viên (FIN, REP-001)
   - Ông Vitou           – Thành viên (PRK, WBS 4.2.2)

2. Bên tiếp nhận — Đại diện Ban Quản Trị Chung cư BlueMoon:
   - Ông/Bà .................................................. – Trưởng Ban Quản Trị
   - Ông/Bà .................................................. – Đại diện Kế toán & Vận hành

II. NỘI DUNG BÀN GIAO VÀ NGHIỆM THU
1. Toàn bộ mã nguồn Backend (Spring Boot 3.3.5, Java 21, Flyway V1–V10) và ứng dụng
   Desktop Client (JavaFX 21) đạt 30/30 Use Cases theo đặc tả SRS v1.0.
2. Kết quả kiểm thử tự động đạt yêu cầu (Unit/Integration/E2E), kiểm thử bảo mật OWASP
   đạt 7/7 tiêu chí và kiểm thử tải 50 CCU đạt 0% lỗi trên toàn bộ ngưỡng SLA <1s/<2s/<5s.
3. Bộ công cụ di chuyển dữ liệu cư dân (WBS 4.2.1), bộ kịch bản triển khai Production
   MySQL 8.0 + TLS + Backup/Restore + đóng gói bộ cài Desktop (WBS 4.2.2).
4. Toàn bộ tài liệu hướng dẫn sử dụng (bluemoon-user-manual.md), tài liệu đào tạo
   (bqt-operations-training-guide.md, bqt-training-curriculum.md) và xác nhận
   hoàn thành đào tạo cán bộ BQT (WBS 4.3.2).

III. KẾT LUẬN
Hai bên thống nhất xác nhận Hệ thống Quản lý Chung cư BlueMoon đã hoàn thành đầy đủ
phạm vi công việc theo WBS và SRS v1.0, đủ điều kiện đưa vào vận hành chính thức.
Biên bản được lập thành 02 bản có giá trị pháp lý như nhau, mỗi bên giữ 01 bản.

ĐẠI DIỆN BÊN BÀN GIAO                        ĐẠI DIỆN BÊN TIẾP NHẬN
(Ký, ghi rõ họ tên)                          (Ký, ghi rõ họ tên)
```
