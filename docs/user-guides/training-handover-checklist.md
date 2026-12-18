# Checklist Sẵn sàng & Biên bản Nghiệm thu Đào tạo – Chuyển giao (WBS 4.3)

> **Mã hạng mục:** `WBS 4.3` — Đào tạo chuyển giao & Nghiệm thu dự án (Phụ trách: **Hoàng Đức Doanh**)  
> **Mục đích:** Xác nhận toàn bộ điều kiện sẵn sàng bàn giao, kết quả đào tạo vận hành cho cán bộ Ban Quản Trị BlueMoon (`WBS 4.3.2`) làm căn cứ ký Biên bản nghiệm thu Milestone 3 (`WBS 4.3.3`).

---

## 1. Ma trận Kiểm tra Hạng mục Bàn giao (Deliverables Readiness Checklist)

| STT | Hạng mục bàn giao | Liên kết / Bằng chứng | Trạng thái | Ghi chú |
| :---: | :--- | :--- | :---: | :--- |
| 1 | Mã nguồn & gói chạy Backend (`v2.0.1`, Flyway `V1`–`V10`) | `backend/` (`299/299` test pass) | [x] Sẵn sàng | Đã tối ưu HikariCP cho 50 CCU |
| 2 | Ứng dụng Desktop Client JavaFX 21 (đủ 10 tab theo RBAC) | `desktop-client/` (`26/26` file biên dịch sạch) | [x] Sẵn sàng | Đã tích hợp `PRK` & `FIN` phí xe |
| 3 | Báo cáo An toàn thông tin & Hiệu năng 50 CCU (`WBS 4.1`) | [security-and-performance-report.md](../qa-reports/security-and-performance-report.md) | [x] Sẵn sàng | 7/7 OWASP đạt, 1.600 req 0 lỗi |
| 4 | Đặc tả REST API đầy đủ các phân hệ (`AAS`, `HOM`, `HRM`, `FIN`, `REP`) | `docs/api-specs/*.md` & `docs/api-specs/requests/*.http` | [x] Sẵn sàng | Có bộ `.http` chạy thử trực tiếp |
| 5 | Tài liệu thiết kế kỹ thuật tách theo module (`HOM`, `REP`) | [hom-design.md](../architecture/hom-design.md), [rep-resident-report-design.md](../architecture/rep-resident-report-design.md) | [x] Sẵn sàng | Kèm sơ đồ Mermaid & ma trận test |
| 6 | Hướng dẫn vận hành cho cán bộ BQT (`v2.0.1`) | [bqt-operations-training-guide.md](bqt-operations-training-guide.md) | [x] Sẵn sàng | Đủ 3 vai trò `ADMIN`, `RESIDENT_MANAGER`, `ACCOUNTANT` |
| 7 | Giáo trình & Kịch bản thực hành đào tạo 90 phút (`WBS 4.3.2`) | [bqt-training-curriculum.md](bqt-training-curriculum.md) | [x] Sẵn sàng | Gồm 5 bài Lab thực hành trên `demo-seed.sql` |
| 8 | Kịch bản kiểm tra trước khi Go-Live Production (`WBS 4.2.2`) | Đổi `JWT_SECRET`, `NATIONAL_ID_AES_KEY`, `NATIONAL_ID_HMAC_KEY`, bật HTTPS | [ ] Thực hiện khi triển khai server thật | Xem mục khuyến nghị tại `../qa-reports/security-and-performance-report.md` |

---

## 2. Checklist Kiểm chứng Trước Buổi Đào tạo (Pre-Training Verification)

- [ ] Máy chủ đào tạo khởi chạy thành công ứng dụng qua `BlueMoon.exe` (hoặc Backend ở chế độ `demo-seed.sql`) không lỗi cơ sở dữ liệu.
- [ ] Máy trạm học viên mở được ứng dụng JavaFX Desktop Client kết nối tới `http://<IP_MAY_CHU>:8080`.
- [ ] Xác nhận đăng nhập thành công cả 3 tài khoản mẫu: `admin`, `quanly`, `ketoan`.
- [ ] Xác nhận máy trạm có sẵn Microsoft Excel / LibreOffice Calc và trình đọc PDF để mở tệp xuất từ `UC-REP-003`, `UC-REP-004` và sao kê `FIN`.
- [ ] Phát bản in hoặc bản mềm [bqt-operations-training-guide.md](bqt-operations-training-guide.md) và [bqt-training-curriculum.md](bqt-training-curriculum.md) cho từng nhóm cán bộ.

---

## 3. Phiếu Đánh giá Năng lực Vận hành Sau Đào tạo (`NFR-USA-001`)

| Vai trò | Tiêu chí kiểm tra thực hành độc lập | Đạt / Chưa đạt | Ghi nhận / Phản hồi của BQT |
| :--- | :--- | :---: | :--- |
| **`ADMIN`** | Đổi mật khẩu lần đầu, tạo/khóa/đặt lại mật khẩu tài khoản, quản lý nhân sự `HRM`, cấu hình `Chính sách phí`, lọc & xuất Excel `Nhật ký thao tác`. | `[ ] Đạt` / `[ ] Chưa đạt` | |
| **`RESIDENT_MANAGER`** | Tạo căn hộ, lập hộ `B1501`, thêm nhân khẩu, đổi chủ hộ, đăng ký tạm trú ≥ 30 ngày, xem lịch sử & cảnh báo hết hạn, phê duyệt đăng ký xe & cấp thẻ xe (`PRK`), xuất báo cáo cư dân Excel/PDF. | `[ ] Đạt` / `[ ] Chưa đạt` | |
| **`ACCOUNTANT`** | Tạo kỳ thu, sinh nghĩa vụ thu kèm phí gửi xe tự động, ghi nhận thanh toán nhiều lần, xuất sao kê Excel, xác nhận che CCCD `****XXXX` khi tra cứu cư dân. | `[ ] Đạt` / `[ ] Chưa đạt` | |
| **An toàn & Xử lý lỗi** | Hiểu rõ cơ chế khóa 15 phút sau 5 lần sai, không chia sẻ tài khoản, phân biệt mẫu `GENERAL` (ẩn CCCD) với `AUTHORITY` (nộp Công an phường). | `[ ] Đạt` / `[ ] Chưa đạt` | |

---

## 4. Mẫu Biên bản Xác nhận Hoàn thành Đào tạo & Chuyển giao Vận hành

```text
CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM
Độc lập - Tự do - Hạnh phúc
----------------------------------------

BIÊN BẢN XÁC NHẬN HOÀN THÀNH ĐÀO TẠO & CHUYỂN GIAO VẬN HÀNH
Dự án: Hệ thống Quản lý Chung cư BlueMoon (v2.0.1)
Hạng mục WBS: 4.3 & 4.3.2 — Đào tạo vận hành cho cán bộ BQT Blue Moon

Thời gian: ...... giờ ......, ngày ...... tháng ...... năm 2026
Địa điểm: Văn phòng Ban Quản Trị Chung cư BlueMoon

I. THÀNH PHẦN THAM DỰ
1. Đại diện Nhóm phát triển (IT3180 - Nhóm 11):
   - Ông Mai Hoàng Sơn          – Trưởng nhóm dự án
   - Ông Hoàng Đức Doanh        – Phụ trách Đào tạo & Chuyển giao (WBS 4.3 / 4.3.2)
2. Đại diện Ban Quản Trị Chung cư BlueMoon:
   - Ông/Bà ...................................... – Trưởng BQT (Vai trò ADMIN)
   - Ông/Bà ...................................... – Cán bộ Quản lý cư dân (RESIDENT_MANAGER)
   - Ông/Bà ...................................... – Kế toán viên (ACCOUNTANT)

II. NỘI DUNG ĐÃ ĐÀO TẠO VÀ BÀN GIAO
1. Đã tổ chức buổi đào tạo thực hành 90 phút theo giáo trình bqt-training-curriculum.md.
2. Đã bàn giao trọn bộ tài liệu hướng dẫn vận hành (bqt-operations-training-guide.md),
   đặc tả API, tài liệu thiết kế kỹ thuật và báo cáo kiểm thử bảo mật – hiệu năng (WBS 4.1).
3. Cán bộ BQT thuộc cả 3 vai trò (ADMIN, RESIDENT_MANAGER, ACCOUNTANT) đã thực hành độc lập
   đạt 100% các bài Lab nghiệp vụ theo tiêu chí NFR-USA-001 (≤ 2 giờ làm quen).

III. KẾT LUẬN
Hai bên thống nhất xác nhận hạng mục Đào tạo vận hành cho cán bộ BQT (WBS 4.3.2) đã hoàn thành,
đủ điều kiện chuyển sang bước Bàn giao hệ thống & Ký biên bản nghiệm thu chính thức (Milestone 3).

ĐẠI DIỆN NHÓM PHÁT TRIỂN                    ĐẠI DIỆN BAN QUẢN TRỊ BLUEMOON
(Ký, ghi rõ họ tên)                         (Ký, ghi rõ họ tên)
```
