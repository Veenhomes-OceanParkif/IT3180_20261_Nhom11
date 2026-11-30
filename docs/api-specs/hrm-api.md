# API Hồ sơ nhân sự (HRM03) - UC-HRM-001, FR-HRM-004

Dành cho Java Desktop. Sprint 1. Cùng quy ước với `docs/AAS_Integration_Guide.md`.

## 1. Quy ước chung

| Mục | Giá trị |
|---|---|
| Base URL | `http://localhost:8080/api/v1` (dev) |
| Xác thực | `Authorization: Bearer <accessToken>` (lấy từ `POST /api/v1/auth/login`) |
| Phân quyền | **Chỉ ADMIN** (UC-HRM-001, BR-HRM-002). Role khác nhận 403 |
| Định dạng | JSON, UTF-8, tên trường `camelCase` |
| Ngày | `yyyy-MM-dd`. Giao diện tự hiển thị `dd/mm/yyyy` |
| SĐT | 10 chữ số thô (`0987654321`). Giao diện tự hiển thị `0987.654.321` |
| CCCD | Chỉ gửi khi tạo. API **không trả CCCD đầy đủ**, chỉ dạng che `****2345` |

Mọi phản hồi bọc trong `ApiResponse`:

```json
{ "success": true, "message": "Tạo hồ sơ nhân sự thành công", "data": { } }
```

Lỗi: `{ "success": false, "message": "<thông báo tiếng Việt>" }`.

`status` nhận: `WORKING`, `ON_LEAVE`, `RESIGNED`.

## 2. Hồ sơ nhân sự `/hrm/employees`

### 2.1 Thêm hồ sơ

`POST /api/v1/hrm/employees` -> `201`

```json
{
  "employeeCode": "NV-0012",
  "fullName": "Phạm Văn Cường",
  "dateOfBirth": "1990-03-12",
  "nationalId": "001090012345",
  "phone": "0987654321",
  "email": "cuong.pv@bluemoon.vn",
  "departmentId": 1,
  "jobPositionId": 1,
  "status": "WORKING",
  "hiredOn": "2024-01-15"
}
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `employeeCode` | Có | Duy nhất, tối đa 20 ký tự (lưu dạng chữ hoa) |
| `fullName` | Có | Không để trống |
| `dateOfBirth` | Có | Không ở tương lai |
| `nationalId` | Có | 12 chữ số (CCCD) hoặc 9 chữ số (CMND), duy nhất |
| `phone` | Có | Đúng 10 chữ số |
| `email` | Không | Đúng định dạng email |
| `departmentId` | Có | Phải có trong danh mục bộ phận |
| `jobPositionId` | Có | Phải có trong danh mục chức danh |
| `status` | Không | Mặc định `WORKING` |
| `hiredOn` | Không | Ngày vào làm |

`data`:

```json
{
  "id": 7, "employeeCode": "NV-0012", "fullName": "Phạm Văn Cường",
  "dateOfBirth": "1990-03-12", "nationalId": "****2345",
  "phone": "0987654321", "email": "cuong.pv@bluemoon.vn",
  "departmentId": 1, "departmentName": "Kỹ thuật",
  "jobPositionId": 1, "jobPositionName": "Nhân viên kỹ thuật",
  "status": "WORKING", "hiredOn": "2024-01-15"
}
```

### 2.2 Tra cứu (có phân trang)

`GET /api/v1/hrm/employees?keyword=&nationalId=&status=&page=0&size=20` -> `200`

- `keyword`: tìm gần đúng theo họ tên hoặc mã nhân viên (không phân biệt hoa thường).
- `nationalId`: khớp chính xác, đúng 9 hoặc 12 chữ số, sai định dạng trả 400.
- `status`: lọc theo trạng thái.
- Các điều kiện kết hợp theo AND. `size` tối đa 100, sắp xếp `id` giảm dần.
- `data` là trang Spring: `content` (mảng hồ sơ như 2.1), `totalElements`, `totalPages`, `number`, `size`.

### 2.3 Chi tiết

`GET /api/v1/hrm/employees/{id}` -> `200`, `data` như 2.1. Không có thì 404.

### 2.4 Cập nhật

`PUT /api/v1/hrm/employees/{id}` -> `200`, `data` là hồ sơ sau cập nhật.

Chỉ gửi các trường cần đổi (trường vắng hoặc `null` là giữ nguyên):

```json
{ "phone": "0912345678", "status": "ON_LEAVE" }
```

Sửa được: `fullName`, `phone`, `email`, `departmentId`, `jobPositionId`, `status`, `hiredOn`.
**Không sửa được**: `employeeCode`, `nationalId`, `dateOfBirth`.

### 2.5 Xóa mềm

`DELETE /api/v1/hrm/employees/{id}` -> `200`, `data` là `null`.

Không xóa vật lý: hồ sơ chuyển sang `RESIGNED`. Hồ sơ đã gắn tài khoản đăng nhập thì từ chối 409 (hãy dùng cập nhật trạng thái). Giao diện phải hiện hộp thoại xác nhận trước khi gọi.

## 3. Danh mục

| API | Mô tả | Mã |
|---|---|---|
| `GET /api/v1/hrm/departments` | Danh sách bộ phận (mảng) | 200 |
| `POST /api/v1/hrm/departments` | Thêm bộ phận | 201 |
| `PUT /api/v1/hrm/departments/{id}` | Sửa bộ phận | 200 |
| `GET /api/v1/hrm/job-positions` | Danh sách chức danh (mảng) | 200 |
| `POST /api/v1/hrm/job-positions` | Thêm chức danh | 201 |
| `PUT /api/v1/hrm/job-positions/{id}` | Sửa chức danh | 200 |

Body: `{ "code": "KT", "name": "Kỹ thuật" }` (`code` tối đa 30, `name` tối đa 100, `code` duy nhất, lưu chữ hoa).
`data`: `{ "id": 1, "code": "KT", "name": "Kỹ thuật" }`.

Chưa có API xóa danh mục.

## 4. Mã lỗi

| Mã | Khi nào |
|---|---|
| 400 | Dữ liệu sai định dạng (CCCD, SĐT, email, ngày sinh, thiếu trường); bộ phận/chức danh không có trong danh mục |
| 401 | Chưa đăng nhập hoặc token hết hạn |
| 403 | Không phải ADMIN, hoặc chưa đổi mật khẩu lần đầu |
| 404 | Không tìm thấy hồ sơ, bộ phận, chức danh |
| 409 | Trùng mã nhân viên, trùng CCCD, trùng mã danh mục, hoặc xóa hồ sơ đã gắn tài khoản |

Giao diện hiện `message` ngay tại màn hình (tiếng Việt, SRS 4.2).

## 5. Lưu ý cho giao diện

- Đổ ô chọn Bộ phận / Chức danh từ mục 3; phản hồi hồ sơ đã có sẵn `departmentName`, `jobPositionName`.
- Tra cứu phải trả dưới 1 giây (NFR-PERF-001): gọi khi bấm Tìm, không gọi mỗi phím gõ.
- Hộp thoại xác nhận trước khi lưu và trước khi xóa (SRS 4.1).
- Tài khoản mới phải đổi mật khẩu lần đầu, nếu không mọi API trả 403.