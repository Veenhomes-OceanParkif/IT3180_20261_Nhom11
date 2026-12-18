# Đặc tả Biểu mẫu Báo cáo Hành chính Chuẩn (FR-REP-004)

Tài liệu này tổng hợp cấu trúc các biểu mẫu xuất Excel/PDF phục vụ Ban Quản trị (BQT) và cơ quan chức năng (Công an Phường / Tổ dân phố), giải quyết rủi ro `RSK-016`.

## 1. Danh sách nhân khẩu theo hộ gia đình (Mẫu NK-01)
Dùng để đối soát và nộp định kỳ cho Công an khu vực.

| STT | Mã căn hộ | Mã hộ | Họ và tên | Ngày sinh | Giới tính | CCCD/CMND | Quan hệ với chủ hộ | Hình thức cư trú | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 0501 | HH-0501 | Nguyễn Văn A | 12/05/1988 | Nam | 001088001234 | Chủ hộ | Thường trú | Đang ở |

## 2. Danh sách biến động nhân khẩu trong tháng (Mẫu BD-02)
Phục vụ `UC-HOM-008` và `UC-REP-003`.

| STT | Ngày hiệu lực | Mã căn hộ | Họ và tên | Loại biến động | Giá trị cũ | Giá trị mới | Người ghi nhận |
|---|---|---|---|---|---|---|---|
| 1 | 01/12/2026 | 0501 | Trần Thị B | Đổi chủ hộ | Nguyễn Văn A | Trần Thị B | can.bo01 |

## 3. Danh sách tạm trú / tạm vắng sắp hết hạn (Mẫu TT-03)
Phục vụ `UC-HOM-006` và `UC-HOM-009`.

| STT | Mã căn hộ | Họ và tên | Loại | Ngày bắt đầu | Ngày kết thúc | Số ngày còn lại | Trạng thái |
|---|---|---|---|---|---|---|---|
| 1 | 1205 | Lê Văn C | Tạm trú | 01/09/2026 | 28/02/2027 | 12 | Sắp hết hạn |
