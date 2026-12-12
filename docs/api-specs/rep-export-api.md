# API Xuất dữ liệu báo cáo theo biểu mẫu – UC-REP-004 (Sprint 3, WBS 3.5.3)

Xuất báo cáo ra **PDF** hoặc **Excel (.xlsx)** theo biểu mẫu. Mọi vai trò đã đăng nhập gọi được; quyền xuất từng loại báo cáo do loại báo cáo đó quy định (không đủ quyền → `403`). Chưa đăng nhập → `401`. Mỗi lần xuất ghi Audit Log `REP_REPORT_EXPORTED` (ai, báo cáo nào, biểu mẫu, bao nhiêu dòng, lúc nào – BR-REP-002).

## 1. Danh mục báo cáo – `GET /api/v1/rep/exports/catalog`
Trả về các báo cáo mà vai trò hiện tại được xuất, mỗi mục gồm `type`, `displayName`, `paramKeys` (các tham số lọc báo cáo hỗ trợ) và `templates[]` (`code`, `name`).

## 2. Xuất file – `GET /api/v1/rep/exports`
| Tham số | Bắt buộc | Mô tả |
| :--- | :--- | :--- |
| `reportType` | Có | Mã loại báo cáo, ví dụ `FEE_STATISTICS` |
| `format` | Có | `PDF` hoặc `EXCEL` |
| `templateCode` | Không | Mã biểu mẫu; bỏ trống = `GENERAL` (mẫu chung) |
| tham số lọc | Không | Riêng từng báo cáo, ví dụ `collectionPeriodId`, `feeTypeId`, `fromDate`, `toDate`, `status` |

Kết quả: tệp nhị phân kèm `Content-Disposition`. Nếu `templateCode` chưa được cấu hình cho báo cáo này, hệ thống dùng mẫu chung và trả header `X-Report-Notice` (mã hóa phần trăm UTF-8) mô tả việc đó (UC-REP-004 3.1).

Lỗi: `400` loại báo cáo không tồn tại / thiếu định dạng / tham số sai; `403` không đủ quyền; `500` lỗi tạo file.

## 3. Báo cáo hiện có
| `reportType` | Vai trò được xuất | Tham số lọc |
| :--- | :--- | :--- |
| `FEE_STATISTICS` (UC-REP-001) | ADMIN, ACCOUNTANT | `collectionPeriodId`, `feeTypeId`, `fromDate`, `toDate`, `status` |

## 4. Biểu mẫu
Dựng sẵn: `GENERAL` (mọi báo cáo, toàn bộ cột không nhạy cảm), `FEE_DEBT` (danh sách hộ còn nợ). Có thể thêm biểu mẫu trong `application.yml`:

```yaml
app:
  report:
    templates:
      FEE_DEBT_SHORT:
        name: Công nợ rút gọn
        report-type: FEE_STATISTICS
        title: DANH SÁCH HỘ CÒN NỢ
        columns: [unitCode, remainingDebt, status]
        include-sensitive: false
```
Chỉ các cột nằm trong biểu mẫu mới được xuất; cột dữ liệu cá nhân nhạy cảm (CCCD, ...) chỉ xuất khi `include-sensitive: true` (UC-REP-004 LC1).

## 5. Thêm loại báo cáo mới (ví dụ UC-REP-003 báo cáo nhân khẩu)
Tạo một Spring `@Component` cài đặt `com.bluemoon.rep.export.ReportProvider` (`type`, `displayName`, `allowedRoles`, `paramKeys`, `build`), trả về `ReportTable` gồm cột và dòng dữ liệu lấy qua query service của module sở hữu (BR-REP-001). Báo cáo mới tự xuất hiện trong danh mục và dùng được PDF/Excel/biểu mẫu mà không phải sửa `ReportExportService`.
