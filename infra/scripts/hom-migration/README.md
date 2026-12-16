# HOM Data Migration & Cleaning Toolkit (WBS 4.2.1)

Công cụ chuẩn hóa, kiểm tra hợp lệ và sinh SQL nạp dữ liệu cho phân hệ **Quản lý Căn hộ & Cư dân (HOM)** từ các file Excel/CSV cũ của Ban Quản trị BlueMoon.

## Tính năng chính
- **Làm sạch & Chuẩn hóa:** Họ tên, SĐT (10 số), CCCD (12 số) / CMND (9 số), ngày sinh (`dd/mm/yyyy` -> `YYYY-MM-DD`), mã căn hộ, diện tích (`DECIMAL(10,2)`).
- **Kiểm tra ràng buộc nghiệp vụ (SRS):**
  - Mã Unit duy nhất, diện tích > 0.
  - Mỗi Unit tối đa 1 Household ở trạng thái `ACTIVE`.
  - CCCD/CMND không trùng lặp.
  - Tạm trú >= 30 ngày; tạm vắng > 3 tháng.
- **Xuất kết quả:** File CSV đã làm sạch, báo cáo dòng lỗi chi tiết và file SQL `INSERT` bọc trong `TRANSACTION`.

## Cách chạy
```bash
python migrate.py --input-dir ./samples --output-dir ./output --generate-sql
```

Chạy kiểm thử:
```bash
python -m unittest discover -s tests -v
```
