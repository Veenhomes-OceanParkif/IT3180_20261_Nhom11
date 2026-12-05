# Đặc tả API Phân hệ Hồ sơ Nhân sự (HRM)

Phạm vi: `UC-HRM-001`, `FR-HRM-001`..`004`, `BR-HRM-001`, `BR-HRM-002`.

---

## 1. Quy ước chung

| Thuộc tính | Quy định |
| :--- | :--- |
| Đường dẫn gốc | `http://localhost:8080/api/v1/hrm` |
| Xác thực | `Authorization: Bearer <accessToken>` |
| Phân quyền | Chỉ `ADMIN` (`BR-HRM-002`). Các vai trò khác nhận mã `403 Forbidden`. |
| Kiểu dữ liệu ngày | Chuỗi ISO `yyyy-MM-dd` (giao diện hiển thị `dd/MM/yyyy`). |
| Số điện thoại | Chuỗi 10 chữ số liên tiếp (ví dụ `0987654321`). |
| Số CCCD/CMND | Chỉ truyền khi tạo mới (9 hoặc 12 chữ số). Cơ sở dữ liệu mã hóa bằng AES-GCM, API chỉ trả về 4 chữ số cuối dạng `****2345`. |
| Trạng thái làm việc | `WORKING`, `ON_LEAVE`, `RESIGNED`. |

Mọi phản hồi trả về trong khung `ApiResponse<T>`:

```json
{
  "success": true,
  "message": "Tạo hồ sơ nhân sự thành công",
  "data": {}
}
```

---

## 2. Quản lý Hồ sơ nhân sự (`/api/v1/hrm/employees`)

### 2.1. Tạo hồ sơ nhân sự

`POST /api/v1/hrm/employees` -> `201 Created`

Payload yêu cầu:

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

Ràng buộc dữ liệu đầu vào:

| Trường | Bắt buộc | Điều kiện hợp lệ |
| :--- | :--- | :--- |
| `employeeCode` | Có | Duy nhất, tối đa 20 ký tự, tự động chuẩn hóa thành chữ in hoa |
| `fullName` | Có | Không để trống, tối đa 150 ký tự |
| `dateOfBirth` | Có | Không vượt quá ngày hiện tại |
| `nationalId` | Có | Đúng 9 chữ số (CMND) hoặc 12 chữ số (CCCD), không trùng với hồ sơ khác |
| `phone` | Có | Đúng 10 chữ số |
| `email` | Không | Đúng định dạng email, tối đa 150 ký tự |
| `departmentId` | Có | Tồn tại trong danh mục bộ phận |
| `jobPositionId` | Có | Tồn tại trong danh mục chức danh |
| `status` | Không | Mặc định là `WORKING` nếu bỏ trống |
| `hiredOn` | Không | Ngày nhận việc (`yyyy-MM-dd`) |

Đối tượng `data` trả về:

```json
{
  "id": 7,
  "employeeCode": "NV-0012",
  "fullName": "Phạm Văn Cường",
  "dateOfBirth": "1990-03-12",
  "nationalId": "****2345",
  "phone": "0987654321",
  "email": "cuong.pv@bluemoon.vn",
  "departmentId": 1,
  "departmentName": "Kỹ thuật",
  "jobPositionId": 1,
  "jobPositionName": "Nhân viên kỹ thuật",
  "status": "WORKING",
  "hiredOn": "2024-01-15"
}
```

### 2.2. Tra cứu và phân trang

`GET /api/v1/hrm/employees?keyword=&nationalId=&status=&page=0&size=20` -> `200 OK`

- `keyword`: Tìm gần đúng theo họ tên hoặc mã nhân viên, không phân biệt chữ hoa/thường.
- `nationalId`: Tra cứu khớp chính xác qua chỉ mục HMAC; trả mã `400` nếu chuỗi nhập không phải 9 hoặc 12 chữ số.
- `status`: Lọc theo `WORKING`, `ON_LEAVE` hoặc `RESIGNED`.
- Các bộ lọc kết hợp theo điều kiện `AND`; `size` giới hạn tối đa `100`, sắp xếp theo `id` giảm dần.
- Trường `data` là đối tượng phân trang chuẩn của Spring (`content`, `totalElements`, `totalPages`, `number`, `size`).

### 2.3. Xem chi tiết hồ sơ

`GET /api/v1/hrm/employees/{id}` -> `200 OK` (trả `404` nếu không tồn tại).

### 2.4. Cập nhật hồ sơ

`PUT /api/v1/hrm/employees/{id}` -> `200 OK`

Chỉ cần truyền các trường muốn thay đổi; các trường bỏ qua hoặc mang giá trị `null` sẽ giữ nguyên dữ liệu hiện có:

```json
{
  "phone": "0912345678",
  "status": "ON_LEAVE"
}
```

- Cho phép sửa: `fullName`, `phone`, `email` (truyền chuỗi rỗng `""` để xóa email), `departmentId`, `jobPositionId`, `status`, `hiredOn`.
- Không cho phép sửa qua API này: `employeeCode`, `nationalId`, `dateOfBirth`.

### 2.5. Xóa mềm hồ sơ

`DELETE /api/v1/hrm/employees/{id}` -> `200 OK`

Hệ thống không xóa vật lý bản ghi mà chuyển `status` sang `RESIGNED`:

- Nếu hồ sơ đã ở trạng thái `RESIGNED`, trả mã `400 Bad Request`.
- Nếu hồ sơ đang gắn với một tài khoản đăng nhập trong `AAS` (kiểm tra qua `EmployeeAccountLinkChecker`), trả mã `409 Conflict`; quản trị viên cần cập nhật trạng thái làm việc thông qua `PUT /api/v1/hrm/employees/{id}`.

---

## 3. Danh mục Bộ phận và Chức danh

| Phương thức | Đường dẫn | Mã thành công | Chức năng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/hrm/departments` | `200 OK` | Lấy toàn bộ danh mục bộ phận |
| `POST` | `/api/v1/hrm/departments` | `201 Created` | Thêm bộ phận mới |
| `PUT` | `/api/v1/hrm/departments/{id}` | `200 OK` | Cập nhật mã hoặc tên bộ phận |
| `GET` | `/api/v1/hrm/job-positions` | `200 OK` | Lấy toàn bộ danh mục chức danh |
| `POST` | `/api/v1/hrm/job-positions` | `201 Created` | Thêm chức danh mới |
| `PUT` | `/api/v1/hrm/job-positions/{id}` | `200 OK` | Cập nhật mã hoặc tên chức danh |

Cấu trúc dữ liệu gửi lên cho cả hai danh mục (`code` duy nhất, tối đa 30 ký tự, lưu in hoa; `name` tối đa 100 ký tự):

```json
{
  "code": "KT",
  "name": "Kỹ thuật vận hành"
}
```

---

## 4. Bảng mã phản hồi lỗi

| Mã HTTP | Tình huống phát sinh |
| :--- | :--- |
| `400 Bad Request` | Sai định dạng CCCD/CMND, SĐT, email, ngày sinh ở tương lai, thiếu trường bắt buộc hoặc mã bộ phận/chức danh không tồn tại. |
| `401 Unauthorized` | Thiếu token xác thực hoặc token đã hết hạn. |
| `403 Forbidden` | Tài khoản gọi API không mang vai trò `ADMIN` hoặc chưa đổi mật khẩu lần đầu. |
| `404 Not Found` | Không tìm thấy hồ sơ nhân sự, bộ phận hoặc chức danh theo `id`. |
| `409 Conflict` | Trùng `employeeCode`, trùng `nationalId`, trùng `code` danh mục, hoặc xóa mềm hồ sơ đã liên kết tài khoản đăng nhập. |
