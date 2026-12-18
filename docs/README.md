# Tài liệu Kỹ thuật và Vận hành - Hệ thống Quản lý Chung cư BlueMoon

Thư mục `docs/` lưu trữ toàn bộ hồ sơ kỹ thuật, đặc tả REST API, báo cáo kiểm thử và tài liệu hướng dẫn vận hành của dự án **BlueMoon Apartment Management System** (Học phần `IT3180` - Mã lớp `172281` - Nhóm 11).

---

## Cấu trúc thư mục

```text
docs/
├── requirements/      # Khảo sát nghiệp vụ & quy chuẩn biểu mẫu báo cáo hành chính
├── architecture/      # Thiết kế kiến trúc, tích hợp liên phân hệ & thiết kế module
├── api-specs/         # Đặc tả hợp đồng REST API & bộ request mẫu (.http)
├── deployment/        # Hướng dẫn triển khai Production Docker, TLS & sao lưu CSDL
├── qa-reports/        # Báo cáo kiểm thử bảo mật OWASP, chịu tải 50 CCU & nghiệm thu
└── user-guides/       # Cẩm nang sử dụng & giáo trình đào tạo Ban Quản trị
```

---

## Danh mục tài liệu chi tiết

### 1. Khảo sát yêu cầu & Biểu mẫu (`requirements/`)
- [Biên bản khảo sát nghiệp vụ Căn hộ & Cư dân (HOM)](requirements/interview-minutes-hom.md)
- [Đặc tả biểu mẫu báo cáo hành chính chuẩn (REP-004)](requirements/administrative-report-templates.md)

### 2. Kiến trúc & Tích hợp liên phân hệ (`architecture/`)
- [Quy ước tích hợp xác thực, phân quyền RBAC, Audit Log & Provider liên phân hệ](architecture/aas-integration-guide.md)
- [Thiết kế kỹ thuật phân hệ Căn hộ & Cư dân (HOM)](architecture/hom-design.md)
- [Thiết kế kỹ thuật phân hệ Báo cáo nhân khẩu & biến động tháng (REP-003, REP-004)](architecture/rep-resident-report-design.md)

### 3. Đặc tả REST API & Bộ Request mẫu (`api-specs/`)
- [Đặc tả API Căn hộ, Hộ gia đình & Nhân khẩu (HOM)](api-specs/hom-api.md)
- [Đặc tả API Bộ phận, Chức danh & Hồ sơ nhân sự (HRM)](api-specs/hrm-api.md)
- [Đặc tả API Loại khoản thu & Chính sách tính phí (FIN-001, FIN-002)](api-specs/fin-policy-api.md)
- [Đặc tả API Kỳ thu, Nghĩa vụ thu, Thanh toán & Bảng kê (FIN-003..008)](api-specs/fin-operations-api.md)
- [Đặc tả API Tra cứu tổng hợp đa phân hệ (REP-002)](api-specs/rep-unified-search-api.md)
- [Đặc tả API Báo cáo thống kê nhân khẩu & biến động tháng (REP-003)](api-specs/rep-resident-report-api.md)
- [Đặc tả API Xuất biểu mẫu báo cáo PDF/Excel (REP-004)](api-specs/rep-export-api.md)
- Bộ tệp kiểm thử nhanh REST Client (`api-specs/requests/`):
  - [aas-requests.http](api-specs/requests/aas-requests.http)
  - [hom-requests.http](api-specs/requests/hom-requests.http)
  - [hrm-requests.http](api-specs/requests/hrm-requests.http)
  - [rep-resident-report-requests.http](api-specs/requests/rep-resident-report-requests.http)

### 4. Triển khai Production & Sao lưu (`deployment/`)
- [Hướng dẫn triển khai máy chủ Production Docker, MySQL 8.0 TLS & Sao lưu tự động](deployment/production-deployment-guide.md)
- [Báo cáo xác minh triển khai & khôi phục dữ liệu Production](deployment/deployment-verification-report.md)

### 5. Đảm bảo chất lượng, Hiệu năng & Nghiệm thu (`qa-reports/`)
- [Báo cáo đánh giá an toàn thông tin OWASP & tối ưu hiệu năng chịu tải 50 CCU](qa-reports/security-and-performance-report.md)
- [Hồ sơ bàn giao hệ thống & biên bản nghiệm thu tổng thể (v2.0.1)](qa-reports/system-acceptance-handover-report.md)
- [Danh mục kiểm tra nghiệm thu mốc Release v1.0 (Sprint 2)](qa-reports/sprint2-acceptance-checklist.md)

### 6. Hướng dẫn sử dụng & Đào tạo Ban Quản trị (`user-guides/`)
- [Cẩm nang sử dụng phần mềm theo 3 vai trò Ban Quản trị](user-guides/bluemoon-user-manual.md)
- [Tài liệu hướng dẫn vận hành & chuyển giao Ban Quản trị](user-guides/bqt-operations-training-guide.md)
- [Giáo trình & kịch bản thực hành đào tạo 90 phút theo vai trò](user-guides/bqt-training-curriculum.md)
- [Danh mục kiểm tra sẵn sàng & biên bản nghiệm thu đào tạo - chuyển giao](user-guides/training-handover-checklist.md)
