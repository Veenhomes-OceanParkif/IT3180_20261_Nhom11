# Tài liệu Hướng dẫn Sử dụng — Hệ thống Quản lý Chung cư BlueMoon

> **Mã hạng mục:** `WBS 4.3.1` — Biên soạn tài liệu hướng dẫn sử dụng (chỉ dành cho nhân sự Ban Quản Trị)
> **Phiên bản tài liệu:** 1.0 (khớp bản phát hành `v2.0.1` của hệ thống)
> **Đối tượng:** nhân sự BQT được cấp tài khoản — Quản trị viên (`ADMIN`), Cán bộ quản lý dân cư (`RESIDENT_MANAGER`), Kế toán (`ACCOUNTANT`)
> **Ứng dụng:** BlueMoon Desktop Client (chạy trên Windows 10/11, giao diện tiếng Việt)
> **Không áp dụng cho cư dân:** cư dân không có tài khoản và không dùng phần mềm này.

Tài liệu này là **sổ tay tra cứu theo công việc**: mỗi mục cho biết *làm gì, bấm ở đâu, hệ thống kiểm tra gì, lỗi thường gặp*. Buổi đào tạo thực hành 90 phút nằm ở tài liệu riêng ([Giáo trình đào tạo](bqt-training-curriculum.md)); danh sách nghiệm thu bàn giao ở [Checklist bàn giao](training-handover-checklist.md).

---

## Mục lục
1. [Làm quen nhanh](#1-làm-quen-nhanh)
2. [Bắt đầu sử dụng](#2-bắt-đầu-sử-dụng)
3. [Quy ước chung của giao diện](#3-quy-ước-chung-của-giao-diện)
4. [Hướng dẫn cho Quản trị viên (ADMIN)](#4-hướng-dẫn-cho-quản-trị-viên-admin)
5. [Hướng dẫn cho Cán bộ quản lý dân cư (RESIDENT_MANAGER)](#5-hướng-dẫn-cho-cán-bộ-quản-lý-dân-cư-resident_manager)
6. [Hướng dẫn cho Kế toán (ACCOUNTANT)](#6-hướng-dẫn-cho-kế-toán-accountant)
7. [Tra cứu tổng hợp và Xuất báo cáo (mọi vai trò)](#7-tra-cứu-tổng-hợp-và-xuất-báo-cáo-mọi-vai-trò)
8. [Lịch công việc định kỳ gợi ý](#8-lịch-công-việc-định-kỳ-gợi-ý)
9. [Quy tắc nghiệp vụ cần nhớ](#9-quy-tắc-nghiệp-vụ-cần-nhớ)
10. [Xử lý sự cố và câu hỏi thường gặp](#10-xử-lý-sự-cố-và-câu-hỏi-thường-gặp)
- [Phụ lục A — Thuật ngữ](#phụ-lục-a--thuật-ngữ) · [Phụ lục B — Trạng thái](#phụ-lục-b--ý-nghĩa-các-trạng-thái) · [Phụ lục C — Thông tin hỗ trợ](#phụ-lục-c--thông-tin-hỗ-trợ)

---

## 1. Làm quen nhanh

### 1.1. Phần mềm giúp được gì
BQT trước đây quản lý bằng Excel và sổ giấy. Phần mềm gom các việc sau vào một nơi:

| Nhóm việc | Nội dung chính |
| :--- | :--- |
| **Cư dân** | Căn hộ, chủ sở hữu/người thuê, hộ gia đình, chủ hộ, nhân khẩu, tạm trú/tạm vắng, lịch sử biến động |
| **Thu phí** | Loại khoản thu, chính sách giá, kỳ thu, nghĩa vụ từng hộ, thanh toán, công nợ, bảng kê/thông báo để in |
| **Gửi xe** | Phương tiện, đăng ký xe, thẻ xe; phí gửi xe tự tính theo từng biển số |
| **Báo cáo** | Thống kê thu phí, báo cáo nhân khẩu theo tháng, xuất Excel/PDF theo biểu mẫu |
| **Quản trị** | Tài khoản, phân quyền, hồ sơ nhân sự, nhật ký thao tác |

### 1.2. Tóm tắt "tôi cần làm gì" theo vai trò

| Vai trò | Việc chính | Đọc mục |
| :--- | :--- | :---: |
| `ADMIN` | Cấp/khóa tài khoản, cấu hình chính sách giá, xem nhật ký, quản lý hồ sơ nhân sự | 4 |
| `RESIDENT_MANAGER` | Căn hộ, hộ gia đình, nhân khẩu, tạm trú/tạm vắng, gửi xe, báo cáo nhân khẩu | 5 |
| `ACCOUNTANT` | Tạo kỳ thu, sinh nghĩa vụ, ghi nhận thanh toán, in bảng kê/thông báo, thống kê | 6 |

### 1.3. Ba nguyên tắc luôn đúng trong phần mềm
1. **Không xóa vật lý dữ liệu quan trọng.** Cư dân, phương tiện, giao dịch tài chính chỉ đổi trạng thái (chuyển đi, ngừng sử dụng, hủy…) và luôn có lịch sử. Nhập sai thì sửa hoặc hủy có lý do, không có nút "xóa vĩnh viễn".
2. **Mọi thao tác quan trọng đều có hộp thoại xác nhận** và được ghi vào Nhật ký thao tác (ai, làm gì, lúc nào). Nhật ký chỉ xem, không sửa/xóa được.
3. **Số liệu đã chốt không tự đổi.** Khi sinh nghĩa vụ thu, hệ thống lưu lại đơn giá, diện tích, biển số tại thời điểm đó. Đổi chính sách giá hoặc diện tích sau này **chỉ áp dụng cho kỳ sau**.

---

## 2. Bắt đầu sử dụng

### 2.1. Khởi động hệ thống
Phần mềm gồm hai phần chạy cùng nhau: **máy chủ (Backend)** và **ứng dụng trên máy trạm (Desktop)**.

- **Cài đặt thật (production):** bộ phận kỹ thuật cài Backend trên máy chủ BQT với cơ sở dữ liệu MySQL, đặt lịch sao lưu hằng ngày và bàn giao tệp cài đặt Desktop. Nhân sự BQT chỉ mở ứng dụng Desktop.
- **Chạy thử / đào tạo trên một máy:**
  1. Nhấp đúp tệp `BlueMoon.exe` tại thư mục gốc (hoặc bản độc lập `BlueMoon-v2.0.1-Windows-x64.exe`), chờ thanh tiến trình dưới chữ `BLUEMOON` hoàn tất để hệ thống tự bật máy chủ kèm dữ liệu mẫu `demo-seed.sql` và mở cửa sổ đăng nhập.
  2. Nếu muốn chạy tách rời bằng dòng lệnh, khởi chạy `mvn spring-boot:run "-Dspring-boot.run.arguments=--app.demo-seed.enabled=true"` trong `backend/` rồi chạy `mvn javafx:run` trong `desktop-client/`.
  3. Nếu máy chủ ở máy khác, người kỹ thuật cấu hình địa chỉ máy chủ (tham số `-Dbluemoon.api=http://<IP>:8080` hoặc biến `BLUEMOON_API`).

> **Cảnh báo dữ liệu:** ở chế độ chạy thử mặc định, dữ liệu **chỉ nằm trong bộ nhớ** — tắt Backend là mất hết. Tuyệt đối không dùng chế độ này để lưu dữ liệu thật của chung cư.

### 2.2. Đăng nhập
1. Mở ứng dụng, nhập **Tên đăng nhập** và **Mật khẩu** do Quản trị viên cấp, bấm **Đăng nhập**.
2. Nếu đây là tài khoản mới hoặc vừa được cấp lại mật khẩu, hệ thống **bắt buộc đổi mật khẩu ngay** trước khi dùng các chức năng khác (không bỏ qua được).
3. Vào được màn hình chính, bạn chỉ thấy các tab đúng với vai trò của mình (xem [mục 2.4](#24-các-tab-theo-vai-trò)).

**Tài khoản khởi tạo khi triển khai mới:** `admin` / `Admin@12345` (chỉ để đăng nhập lần đầu, đổi mật khẩu ngay).
**Tài khoản dùng cho đào tạo (dữ liệu mẫu):** `admin` / `Admin@12345`, `quanly` / `Demo@12345` (cán bộ dân cư), `ketoan` / `Demo@12345` (kế toán). Không dùng các tài khoản này trên dữ liệu thật.

| Quy tắc đăng nhập | Giá trị |
| :--- | :--- |
| Mật khẩu | Tối thiểu **8 ký tự**, khác mật khẩu hiện tại |
| Sai mật khẩu liên tiếp | **5 lần** thì tài khoản bị **khóa tạm 15 phút** (hoặc nhờ `ADMIN` bấm **Mở khóa 15p**) |
| Phiên làm việc | Mặc định hết hạn sau 24 giờ (kỹ thuật có thể cấu hình ngắn hơn); khi hết hạn, hệ thống yêu cầu đăng nhập lại |
| Thông báo khi sai | Chỉ báo chung "tên đăng nhập hoặc mật khẩu không đúng" (không tiết lộ sai ở đâu) |

### 2.3. Hồ sơ cá nhân, đổi mật khẩu, đăng xuất
Ở thanh phía trên màn hình chính:
- **Hồ sơ cá nhân:** xem họ tên, tên đăng nhập, vai trò (chỉ đọc); sửa họ tên, số điện thoại (đúng 10 chữ số), email.
- **Đổi mật khẩu:** nhập mật khẩu hiện tại, mật khẩu mới (tối thiểu 8 ký tự), nhập lại mật khẩu mới.
- **Đăng xuất:** kết thúc phiên, ghi nhật ký.

### 2.4. Các tab theo vai trò

| Tab | `ADMIN` | `RESIDENT_MANAGER` | `ACCOUNTANT` |
| :--- | :---: | :---: | :---: |
| Tài khoản | ✔ | — | — |
| Nhật ký thao tác | ✔ | — | — |
| Nhân sự | ✔ | — | — |
| Chính sách phí | ✔ cấu hình chính sách, xem loại khoản thu | — | ✔ quản lý loại khoản thu, **chỉ xem** chính sách |
| Thu phí & Công nợ | ✔ xem | — | ✔ toàn quyền |
| Cư dân & căn hộ | chỉ xem + xuất | ✔ toàn quyền | chỉ xem + xuất (CCCD bị che) |
| Quản lý gửi xe | — | ✔ | — |
| Báo cáo cư dân | ✔ | ✔ | — |
| Tra cứu tổng hợp | ✔ | ✔ | ✔ |
| Xuất báo cáo | ✔ | ✔ | ✔ |

Không thấy một tab nghĩa là vai trò của bạn không có quyền ở đó. Nếu cần quyền khác, nhờ `ADMIN` đổi vai trò.

---

## 3. Quy ước chung của giao diện

| Nội dung | Cách hoạt động |
| :--- | :--- |
| **Danh sách nhiều trang** | Dùng nút **‹ Trước / Sau ›** ở cuối bảng; ô **Tìm** để lọc, **Tải lại** để làm mới |
| **Ngày tháng** | Nhập và hiển thị dạng `dd/mm/yyyy` (ví dụ `15/12/2026`); kỳ báo cáo dạng `MM/YYYY` |
| **Tiền** | Ngăn nghìn bằng dấu chấm: `598.500`; đơn vị đồng (VNĐ) |
| **Diện tích** | Mét vuông, tối đa 2 chữ số thập phân (ví dụ `85,50`) |
| **Hộp thoại xác nhận** | Hiện trước khi lưu/kết thúc/hủy dữ liệu quan trọng; đọc kỹ nội dung rồi mới đồng ý |
| **Thông báo lỗi** | Cho biết trường nào sai, sai gì, sửa thế nào. Lỗi hệ thống/kết nối được báo riêng, không nhầm với lỗi nhập liệu |
| **CCCD/CMND** | 12 chữ số (CCCD) hoặc 9 chữ số (CMND), **không trùng** giữa các cư dân. Kế toán và một số màn hình chỉ thấy dạng che `****1234` |
| **Số điện thoại** | Đúng 10 chữ số |
| **Chọn nhiều dòng** | Giữ `Ctrl` hoặc `Shift` khi bấm (dùng ở màn hình Bảng kê) |
| **Xuất file** | Hộp thoại Lưu tệp hiện ra; chọn nơi lưu. Mọi lần xuất đều được ghi nhật ký |

---

## 4. Hướng dẫn cho Quản trị viên (`ADMIN`)

### 4.1. Cấp và quản lý tài khoản — tab **Tài khoản**
Không có đăng ký tài khoản công khai: chỉ `ADMIN` cấp tài khoản cho nhân sự BQT. Mỗi tài khoản có **đúng một** vai trò.

**Tạo tài khoản**
1. Bấm **Tạo tài khoản**.
2. Nhập tên đăng nhập (3–50 ký tự, không trùng), họ tên, chọn vai trò (`ADMIN`, `ACCOUNTANT` hoặc `RESIDENT_MANAGER`), mật khẩu tạm (tối thiểu 8 ký tự), và (tùy chọn) hồ sơ nhân sự muốn gắn.
3. Xác nhận. Tài khoản mới được đánh dấu **bắt buộc đổi mật khẩu lần đầu**; gửi mật khẩu tạm cho nhân viên theo cách an toàn.

**Các thao tác khác** (chọn dòng rồi bấm nút):

| Nút | Dùng khi | Lưu ý |
| :--- | :--- | :--- |
| **Sửa** | Đổi họ tên, vai trò, hồ sơ nhân sự gắn kèm | Hồ sơ nhân sự chỉ gắn được cho **một** tài khoản |
| **Khóa / Mở lại** | Nhân viên nghỉ hoặc tạm ngừng quyền | Tài khoản bị khóa không đăng nhập được |
| **Mở khóa 15p** | Nhân viên nhập sai 5 lần, không muốn chờ | Hết khóa tự động sau 15 phút |
| **Cấp lại mật khẩu** | Quên mật khẩu | Đặt mật khẩu tạm; người dùng phải đổi ở lần đăng nhập kế tiếp |

> **Luôn phải còn ít nhất một `ADMIN` đang hoạt động.** Hệ thống từ chối khóa hoặc đổi vai trò của quản trị viên cuối cùng.

### 4.2. Xem nhật ký thao tác — tab **Nhật ký thao tác**
1. Chọn **Từ ngày / Đến ngày** (từ ngày không được sau đến ngày), có thể nhập **Tài khoản**, **Loại thao tác** (ví dụ `LOGIN`), **Từ khóa chi tiết**.
2. Bấm **Tìm**. Kết quả sắp xếp mới nhất trước.
3. Chọn một dòng rồi bấm **Chi tiết** để xem đầy đủ nội dung thao tác.
4. Bấm **Xuất Excel** để lưu kết quả đang lọc (việc xuất cũng được ghi nhật ký).

Nhật ký ghi: đăng nhập/đăng xuất, thêm/sửa/xóa mềm dữ liệu, thu phí và hủy giao dịch, xuất file. **Không ai sửa hay xóa được nhật ký**, kể cả `ADMIN`.

### 4.3. Quản lý hồ sơ nhân sự — tab **Nhân sự**
Hồ sơ nhân sự cơ bản (không gồm chấm công, ca trực).
1. Bấm **Thêm hồ sơ**; nhập mã nhân viên (không trùng), họ tên, ngày sinh, CCCD/CMND (không trùng), số điện thoại (10 chữ số), email, **bộ phận**, **chức danh**, trạng thái làm việc (`WORKING` đang làm, `ON_LEAVE` tạm nghỉ, `RESIGNED` đã nghỉ việc).
2. **Danh mục:** quản lý danh sách bộ phận và chức danh dùng cho hồ sơ.
3. **Sửa / đổi trạng thái:** cập nhật thông tin hoặc chuyển trạng thái làm việc.
4. **Xóa (chuyển Đã nghỉ việc):** nút này **không xóa dữ liệu**, chỉ chuyển nhân viên sang `RESIGNED`. Hồ sơ đã gắn tài khoản không bị xóa; khóa tài khoản ở tab Tài khoản nếu cần.

CCCD nhân sự được mã hóa khi lưu.

### 4.4. Cấu hình giá và loại khoản thu — tab **Chính sách phí**
Tab có hai phần: **Loại khoản thu** và **Chính sách tính phí**. `ACCOUNTANT` tạo/sửa **Loại khoản thu**; chỉ `ADMIN` tạo/sửa/kết thúc **Chính sách tính phí** (đơn giá không được ghi cứng trong phần mềm).

**a) Loại khoản thu** (thường do Kế toán tạo): bấm **Thêm loại khoản thu** → nhập **Mã khoản thu** (không trùng), **Tên**, **Nhóm** (Phí dịch vụ, Phí quản lý, Phí gửi xe, Đóng góp tự nguyện, Khoản thu khác), **Tính chất** (Bắt buộc/Tự nguyện), mô tả.
- Nhóm **Đóng góp tự nguyện** chỉ được đặt là *Tự nguyện*.
- **Ngừng sử dụng** một loại khoản thu: bị chặn nếu còn kỳ thu đang mở.
- Bộ khoản thu có sẵn khi cài đặt: `SVC` (dịch vụ), `MGMT` (quản lý), `PRK` (gửi xe), `DONATE` (đóng góp tự nguyện).

**b) Chính sách tính phí:** bấm **Thêm chính sách** → chọn:

| Trường | Ý nghĩa |
| :--- | :--- |
| **Loại khoản thu** | Khoản thu mà chính sách áp dụng |
| **Phương thức tính** | *Theo diện tích căn hộ* (diện tích × đơn giá), *Cố định theo hộ*, *Theo phương tiện* (số xe × đơn giá), *Nhập trực tiếp khi thu* |
| **Đơn giá (VNĐ)** | Số ≥ 0 |
| **Chu kỳ** | Hàng tháng, Một lần, Theo đợt vận động |
| **Loại Unit áp dụng** | Mọi loại căn hộ, hoặc chỉ Căn hộ/Penthouse/Kiot |
| **Loại xe** *(chỉ với "Theo phương tiện")* | *Mọi loại xe — cùng đơn giá*, hoặc riêng *Xe máy* / *Ô tô* |
| **Hiệu lực từ / đến** | Ngày bắt đầu; để trống "đến" nếu vô thời hạn |

**Ví dụ cấu hình chuẩn của chung cư BlueMoon:**
- Phí quản lý `MGMT`: *Theo diện tích*, `7.000` đ/m²/tháng, hiệu lực từ 01/01/2026.
- Phí gửi xe `PRK`: tạo **hai** chính sách *Theo phương tiện* — Loại xe **Xe máy** `70.000` đ/xe/tháng và Loại xe **Ô tô** `1.200.000` đ/xe/tháng.

**Quy tắc cần nhớ:**
- Hai chính sách cùng loại khoản thu, cùng loại căn hộ (và cùng loại xe) **không được chồng thời gian hiệu lực**. Muốn đổi giá: bấm **Kết thúc hiệu lực** chính sách cũ rồi tạo chính sách mới có hiệu lực từ ngày kế tiếp.
- Chính sách mới **chỉ áp dụng cho nghĩa vụ sinh sau ngày hiệu lực**; các khoản đã sinh giữ nguyên giá cũ.
- Kế toán không sinh được nghĩa vụ của khoản bắt buộc nếu chưa có chính sách hiệu lực: Kế toán sẽ nhắn `ADMIN` cấu hình.
- Tùy chọn **Chỉ hiện đang hiệu lực** / **Hiện cả loại đã ngừng** giúp lọc danh sách.

---

## 5. Hướng dẫn cho Cán bộ quản lý dân cư (`RESIDENT_MANAGER`)

### 5.1. Màn hình **Cư dân & căn hộ**
Gồm các thẻ: **Căn hộ**, **Hộ gia đình**, **Nhân khẩu**, **Lịch sử biến động**, **Cảnh báo hết hạn**. Ô lọc phía trên mỗi thẻ cho phép tìm theo mã căn hộ, tầng, họ tên, mã hộ/tên chủ hộ hoặc **CCCD (9 hoặc 12 số, khớp chính xác)**. Nút **Xuất Excel** lưu danh sách đang hiển thị.

### 5.2. Căn hộ và chủ sở hữu / người thuê
**Thêm căn hộ**
1. Thẻ **Căn hộ** → **Thêm căn hộ**.
2. Nhập mã căn hộ (không trùng, ví dụ `A1205`: chữ tòa + tầng + số phòng), tầng, loại (Căn hộ `APARTMENT`, Penthouse `PENTHOUSE`, Kiot `KIOSK`), diện tích m² (lớn hơn 0).
3. Xác nhận.

**Trạng thái Trống / Đang ở không sửa tay:** hệ thống tự suy ra từ việc căn hộ có hộ gia đình đang cư trú hay không.
**Sửa diện tích:** chỉ áp dụng cho kỳ thu sau; các khoản đã sinh giữ diện tích cũ (hệ thống có cảnh báo trước khi lưu).
**Căn hộ đã có hộ hoặc khoản thu** không xóa được; dùng chức năng ngừng sử dụng.

**Ghi nhận chủ sở hữu / người đại diện thuê:** chọn căn hộ → **Chủ sở hữu / Thuê** → **Thêm chủ sở hữu / thuê** → chọn vai trò (`OWNER` hoặc người đại diện thuê), nhập họ tên, CCCD, SĐT, email, ngày hiệu lực. Khi đổi chủ, **kết thúc hiệu lực bản ghi cũ trước**; hai bản ghi cùng vai trò không được chồng thời gian. *Chủ sở hữu, người đại diện thuê và chủ hộ là ba khái niệm khác nhau và có thể là ba người khác nhau.*

### 5.3. Hộ gia đình và chủ hộ
**Tạo hộ cho căn hộ còn trống**
1. Thẻ **Hộ gia đình** → **Tạo hộ gia đình (kèm thông tin chủ hộ)**.
2. Chọn căn hộ, nhập mã hộ (không trùng, ví dụ `HH-A1205-02`), ngày bắt đầu cư trú và thông tin chủ hộ: họ tên, ngày sinh, giới tính, CCCD/CMND, SĐT, email.
3. Xác nhận. Căn hộ chuyển sang **Đang ở**.

Mỗi căn hộ chỉ có **một hộ đang cư trú** tại một thời điểm; nếu đã có, hệ thống từ chối và hiển thị hộ hiện hành.

**Xem chi tiết hộ:** chọn hộ → **Chi tiết / thành viên** (có danh sách **Thành viên** và **Lịch sử chủ hộ**).

**Đổi chủ hộ** (cần ít nhất một thành viên khác đang cư trú): mở **Chi tiết / thành viên** → **Đổi chủ hộ** → chọn thành viên làm chủ hộ mới và ngày hiệu lực (không trước ngày bắt đầu của chủ hộ hiện tại) → xác nhận. Chủ hộ cũ được ghi ngày kết thúc, không mất dữ liệu.
**Kết thúc vai trò chủ hộ khi chưa có người thay:** hệ thống cho phép nhưng cảnh báo hộ sẽ ở trạng thái **thiếu chủ hộ**; bạn phải xác nhận, và sau đó nên chỉ định chủ hộ mới sớm.

**Kết thúc cư trú của hộ** (cả hộ chuyển đi): chọn **Kết thúc cư trú**. Hệ thống **chặn** nếu còn thành viên đang cư trú chưa xử lý (hãy chuyển đi/chuyển hộ trước) và liệt kê những người đó. Nếu hộ còn công nợ, vẫn kết thúc được; **công nợ ở lại với hộ cũ**, không chuyển sang hộ mới.

### 5.4. Nhân khẩu
Thẻ **Nhân khẩu** (hoặc từ chi tiết hộ → **Thêm nhân khẩu**).

**Thêm nhân khẩu vào hộ:** nhập họ tên, ngày sinh (không ở tương lai), giới tính, CCCD/CMND (không bắt buộc với trẻ em chưa có giấy tờ; nếu nhập thì không được trùng), quê quán, nghề nghiệp, **quan hệ với chủ hộ**, **loại cư trú**:
- *Thường trú* — ở lâu dài.
- *Tạm trú* — bắt buộc nhập thêm thông tin tạm trú (mục 5.5).
- *Tạm vắng* — bắt buộc nhập thêm thông tin tạm vắng (mục 5.5).

**Chuyển đi hoặc qua đời:** chọn nhân khẩu → **Chuyển đi / qua đời** → chọn *Đã chuyển đi (MOVED_OUT)* hoặc *Đã qua đời (DECEASED)*, nhập ngày hiệu lực. Dữ liệu **không bị xóa**, chỉ đổi trạng thái và ghi lịch sử. Người đã ghi nhận qua đời **không thể phục hồi** về đang cư trú. Nếu người đó là chủ hộ, phải đổi chủ hộ trước hoặc cùng lúc.
**Chuyển sang hộ khác:** chọn **Chuyển hộ**, nhập lý do và quan hệ với chủ hộ mới. Nếu người chuyển là chủ hộ cũ, nhập luôn chủ hộ mới cho hộ cũ (nếu có).

> *Loại cư trú* (thường trú/tạm trú/tạm vắng) và *trạng thái* (đang cư trú/đã chuyển đi/đã qua đời) là **hai thông tin độc lập**.

### 5.5. Tạm trú / Tạm vắng
Chọn nhân khẩu → **Tạm trú / Tạm vắng** (hai thẻ **Tạm trú** và **Tạm vắng**).

| | Tạm trú | Tạm vắng |
| :--- | :--- | :--- |
| Thời hạn bắt buộc | **từ 30 ngày trở lên** | **trên 3 tháng** |
| Phải nhập | Ngày bắt đầu, ngày kết thúc | Lý do, ngày đi, ngày về dự kiến |
| Quy tắc chung | Không chồng thời gian với bản ghi khác của cùng nhân khẩu | |

Đây là **quy tắc riêng của dự án**, không phải kết luận pháp lý. Nếu nhập thiếu thời hạn, hệ thống báo rõ ngưỡng đang áp dụng.

**Gia hạn / kết thúc sớm:** bấm **Gia hạn / Kết thúc sớm** để gia hạn, hoặc ghi nhận ngày về thực tế; khi kết thúc, loại cư trú trả về *Thường trú*.

### 5.6. Lịch sử biến động và cảnh báo hết hạn
- **Lịch sử biến động:** nhập ID hộ hoặc nhân khẩu (hoặc bấm **Lịch sử biến động** từ thẻ Hộ gia đình/Nhân khẩu), chọn **Từ ngày/Đến ngày** → **Tra cứu**; **Chi tiết** xem giá trị cũ/mới, ngày hiệu lực, người ghi nhận. **Xuất biến động tháng (.xlsx)** lưu danh sách.
- **Cảnh báo hết hạn:** thẻ **Cảnh báo hết hạn** liệt kê tạm trú/tạm vắng sắp hết hạn hoặc **quá hạn** (số ngày còn lại âm). Ô **Báo trước (ngày)** chỉnh số ngày báo trước (mặc định **7 ngày**); **Lưu ngưỡng mặc định** lưu lại cho lần sau. Bấm **Gia hạn / Kết thúc (UC-HOM-006)** để xử lý trực tiếp. Hệ thống chỉ cảnh báo, **không tự đổi** trạng thái cư trú.

### 5.7. Quản lý gửi xe — tab **Quản lý gửi xe**
Ba thẻ: **Phương tiện**, **Đăng ký xe**, **Thẻ xe**. Loại xe có hai giá trị: **Xe máy** (`MOTORBIKE`) và **Ô tô** (`CAR`).

**Quy trình chuẩn từ đầu đến cuối**

1. **Nhập xe.** Thẻ **Phương tiện** → **Thêm xe**: chọn căn hộ, loại xe, biển số (không trùng với xe đang hoạt động khác), hãng xe, màu. Nếu căn hộ chưa có hộ đang cư trú, hệ thống hỏi xác nhận trước khi lưu.
2. **Tạo đăng ký.** Thẻ **Đăng ký xe** → **Tiếp nhận đăng ký** cho xe đã nhập (trạng thái *chờ duyệt*).
3. **Duyệt.** Chọn đăng ký → **Phê duyệt** (xe chuyển sang *đang hoạt động*, đủ điều kiện tính phí) hoặc **Từ chối** (**bắt buộc nhập lý do**). Đăng ký đã xử lý không xử lý lại được.
4. **Cấp thẻ.** Thẻ **Thẻ xe** → **Cấp thẻ**: chọn đăng ký đã duyệt, nhập số thẻ (chữ cái, chữ số, dấu gạch ngang, tối đa 50 ký tự, không trùng). Mỗi xe có tối đa một thẻ đang cấp.

**Các tình huống thường gặp**

| Tình huống | Thao tác |
| :--- | :--- |
| Cư dân báo mất/hỏng thẻ | Thẻ xe → **Báo mất / Vô hiệu hóa** → rồi **Cấp lại thẻ** (nhập số thẻ mới) |
| Cư dân trả thẻ | **Thu hồi thẻ** |
| Hộ bán xe/ngừng gửi | Thẻ Phương tiện → **Ngừng sử dụng** (đồng thời vô hiệu hóa thẻ đang cấp). Từ kỳ thu sau, xe không còn bị tính phí |
| Đăng ký sai | **Hủy đăng ký** (nhập lý do); nếu đã duyệt thì xe bị ngừng và thẻ bị vô hiệu hóa |
| Xem ai đã làm gì | Nút **Lịch sử / Lịch sử trạng thái** của từng xe và thẻ |

**Liên quan đến thu phí:** phần mềm chỉ tính phí cho xe **đang hoạt động, có đăng ký đã duyệt còn hiệu lực tại ngày bắt đầu kỳ thu, và thuộc căn hộ có hộ đang cư trú**. Vì vậy, duyệt đăng ký và cập nhật trạng thái xe **trước khi** Kế toán sinh nghĩa vụ của kỳ.

### 5.8. Báo cáo nhân khẩu theo tháng — tab **Báo cáo cư dân**
1. Nhập **Kỳ (MM/YYYY)**, ví dụ `11/2026`, bấm **Tổng hợp báo cáo**. Có thể chọn các tháng đã qua (số liệu được dựng lại đúng tháng đó).
2. Đọc các số: tổng số hộ, nhân khẩu, nam/nữ/khác, thường trú/tạm trú/tạm vắng, trẻ em / độ tuổi lao động / cao tuổi, căn hộ đang ở/trống. *Mặc định: trẻ em từ 15 tuổi trở xuống; lao động từ 16 đến 60 tuổi; các mốc này có thể được kỹ thuật đổi trong cấu hình.*
3. Hai thẻ danh sách: **Danh sách nhân khẩu trong kỳ** và **Danh sách biến động trong tháng**.
4. Chọn **Biểu mẫu xuất**, rồi **Xuất Excel (.xlsx)** hoặc **Xuất PDF (.pdf)**.

Biểu mẫu có sẵn: *Mẫu chung* (tự ẩn dữ liệu cá nhân nhạy cảm, dùng gửi nội bộ) và các *mẫu cơ quan chức năng* (giữ đủ thông tin định danh để nộp công an phường). Chỉ chọn mẫu đủ thông tin khi thực sự cần nộp cho cơ quan có thẩm quyền; mọi lần xuất đều được ghi nhật ký.

---

## 6. Hướng dẫn cho Kế toán (`ACCOUNTANT`)

Làm việc chủ yếu ở tab **Thu phí & Công nợ** (5 thẻ) và phần **Loại khoản thu** của tab **Chính sách phí**.

```
Loại khoản thu  →  (ADMIN) Chính sách giá  →  Tạo kỳ thu  →  Mở kỳ  →  Sinh nghĩa vụ
   →  In bảng kê/thông báo  →  Ghi nhận thanh toán  →  Theo dõi công nợ  →  Đóng kỳ  →  Thống kê
```

### 6.1. Thẻ **Kỳ thu & Sinh nghĩa vụ**
**Tạo kỳ thu / đợt đóng góp**
1. Bấm **Tạo kỳ thu**. Nhập **Mã kỳ thu** (không trùng, ví dụ `MGMT-2026-11`), **Tên kỳ thu**, chọn loại khoản thu, **Ngày bắt đầu**, **Ngày kết thúc**, **Hạn nộp** (không trước ngày bắt đầu). Tùy chọn **Mở kỳ ngay (OPEN)**.
2. Hệ thống từ chối nếu mã trùng, hoặc đã có kỳ cùng loại khoản thu trùng khoảng thời gian, hoặc khoản bắt buộc chưa có chính sách giá hiệu lực (nhắn `ADMIN`).

**Mở, đóng kỳ:** **Mở kỳ (OPEN)** để bắt đầu thu; **Đóng kỳ (CLOSED)** khi kết thúc. *Sau khi đóng, không thể sinh thêm nghĩa vụ hoặc hủy giao dịch thuộc kỳ đó.*

**Sinh nghĩa vụ thu** (kỳ phải ở trạng thái OPEN)
1. Chọn kỳ → **Sinh nghĩa vụ thu**.
2. Hệ thống lấy các căn hộ **có hộ đang cư trú**, tính số phải thu rồi hiển thị **bản xem trước** (số hộ, tổng tiền).
3. Kiểm tra rồi xác nhận. Toàn bộ nghĩa vụ được lưu trong một lần; lỗi giữa chừng thì hủy cả lô, không để dở dang.
4. Có thể **chạy lại** mà không sợ trùng: hộ đã có nghĩa vụ trong kỳ được bỏ qua (kết quả báo số hộ bị bỏ qua).

Cách tính số phải thu theo phương thức của chính sách:

| Phương thức | Số phải thu |
| :--- | :--- |
| Theo diện tích | Diện tích căn hộ × đơn giá (ví dụ `85,50 × 7.000 = 598.500`) |
| Cố định theo hộ | Đơn giá |
| Theo phương tiện (phí gửi xe) | Số xe đủ điều kiện × đơn giá của **từng loại xe** (có dòng chi tiết từng biển số) |
| Nhập trực tiếp khi thu / đóng góp tự nguyện | `0` lúc sinh; nhập số tiền khi thu |

Căn hộ **không có hộ đang cư trú** thì không sinh nghĩa vụ (được liệt kê trong báo cáo kết quả).

**Các nút phụ:** **Chi tiết khoản thu / xe** (xem từng biển số của phí gửi xe), **Hủy nghĩa vụ** (chỉ khi chưa có thanh toán; nếu đã thu, phải hủy giao dịch trước), **Tải kỳ thu** để làm mới.

### 6.2. Thẻ **Công nợ & Thanh toán**
**Tìm nghĩa vụ:** gõ căn hộ / mã hộ / mã kỳ vào ô tìm, chọn thêm bộ lọc trên màn hình (kỳ thu, trạng thái) rồi bấm **Tìm**. Bảng hiển thị phải thu, đã thu, còn nợ, trạng thái. **Lịch sử thu** hiển thị toàn bộ giao dịch của khoản đó (kể cả giao dịch đã hủy).

**Ghi nhận thanh toán**
1. Chọn nghĩa vụ → **Ghi nhận thanh toán**.
2. Nhập **Số tiền thực nhận (VNĐ)** (lớn hơn 0, không ở tương lai), **Phương thức** (**Tiền mặt (CASH)** hoặc chuyển khoản), **Người nộp tiền**.
3. Với chuyển khoản: **Số tham chiếu ngân hàng** là **bắt buộc và không được trùng** giao dịch khác (dùng để đối soát).
4. Xác nhận. Hệ thống cấp **số phiếu thu**, cập nhật số đã thu, còn nợ và trạng thái.

| Trường hợp | Kết quả |
| :--- | :--- |
| Thu đủ | `PAID`, còn nợ 0 |
| Thu thiếu | `PARTIAL`, còn nợ = phải thu − đã thu |
| Thu nhiều lần cho một khoản | Cộng dồn |
| **Thu vượt** số còn nợ | **Không bị từ chối**: phần áp dụng = số còn nợ, **phần vượt được ghi riêng** và hiển thị rõ để xử lý theo quy định của BQT |
| Khoản đã `PAID` mà vẫn nhận tiền | Phải tích **Xác nhận thanh toán vượt (nếu đã PAID)** |

**Đóng góp tự nguyện:** với đợt đóng góp, hệ thống sinh nghĩa vụ mức 0 cho mọi hộ. Khi hộ đóng, nhập số tiền hộ tự nguyện đóng rồi ghi nhận thanh toán; xem tổng quyên góp ở thẻ Thống kê. *Phần mềm chỉ quản lý khoản đã thu, không quản lý chi quỹ.*

### 6.3. Thẻ **Lịch sử giao dịch** — hủy giao dịch ghi nhầm
1. Tìm giao dịch theo số phiếu thu / người nộp / số tham chiếu.
2. Chọn giao dịch → **Hủy giao dịch (VOIDED)** → nhập **Lý do hủy (bắt buộc)** → xác nhận.
3. Giao dịch chuyển sang `VOIDED` (**không bị xóa**), công nợ được tính lại. Sau đó ghi nhận lại giao dịch đúng.

Không hủy được giao dịch đã hủy, hoặc giao dịch thuộc kỳ đã đóng.

### 6.4. Thẻ **Bảng kê & Thông báo** — in thông báo thu phí
Dùng để BQT in và gửi thủ công cho cư dân (phần mềm không gửi Email/SMS/Zalo).
1. Chọn **kỳ thu**, bấm **Xem trước** để xem từng hộ, công thức, phải thu/đã thu/còn nợ.
2. (Tuỳ chọn) chọn một số dòng bằng `Ctrl`/`Shift` + bấm để chỉ xuất các hộ đó; **không chọn dòng nào = xuất tất cả các hộ trong kỳ**.
3. Chọn kiểu: **Thông báo từng hộ** (mỗi hộ một trang, có hạn nộp) hoặc **Bảng kê tổng hợp toàn kỳ**; chọn định dạng **PDF** hoặc **Excel**.
4. Bấm **Xuất file để in** và chọn nơi lưu.

Với phí gửi xe, thông báo liệt kê **từng biển số** và đơn giá của từng xe. Hộ không có nghĩa vụ trong kỳ được bỏ qua và nêu rõ ở cuối báo cáo. Mỗi lần xuất được ghi nhật ký.

### 6.5. Thẻ **Thống kê thu phí**
Chọn kỳ thu (hoặc "Tất cả kỳ thu") và trạng thái, bấm **Thống kê** để xem: tổng phải thu, đã thu, còn nợ, **tỷ lệ thu**, số hộ đã đóng/còn thiếu/chưa đóng, tổng quyên góp tự nguyện và danh sách hộ. **Xuất CSV** lưu bảng này.

### 6.6. Phí gửi xe — Kế toán cần biết gì
- Giá xe máy/ô tô do `ADMIN` đặt ở **Chính sách phí** (mục 4.4). Nếu chưa có chính sách cho loại xe nào thì loại xe đó không tính được.
- Số xe lấy tự động từ phân hệ gửi xe tại **ngày bắt đầu kỳ thu**; xe vừa đăng ký sau ngày đó thuộc kỳ sau (không chia theo ngày).
- Nếu cư dân báo đã đăng ký xe mà thông báo thiếu xe, kiểm tra với Cán bộ dân cư xem đăng ký đã **được duyệt** và xe đang **hoạt động** trước ngày bắt đầu kỳ chưa.

---

## 7. Tra cứu tổng hợp và Xuất báo cáo (mọi vai trò)

### 7.1. Tab **Tra cứu tổng hợp**
Nhập **mã căn hộ** (ví dụ `A1205`) hoặc **số CCCD/CMND** (9 hoặc 12 chữ số) rồi bấm **Tra cứu tổng hợp**. Màn hình gom thông tin từ nhiều phân hệ trong một chỗ; **bạn chỉ thấy các khối đúng quyền**:

| Khối | `ADMIN` | `RESIDENT_MANAGER` | `ACCOUNTANT` |
| :--- | :---: | :---: | :---: |
| Cư trú (hộ, chủ hộ, nhân khẩu) | ✔ | ✔ | ✔ (CCCD che `****1234`) |
| Công nợ | ✔ | — | ✔ |
| Phương tiện | ✔ | ✔ | — |

Các nút **Mở màn hình …** đưa bạn sang tab chi tiết tương ứng. Nếu một phân hệ tạm thời không trả lời, phần còn lại vẫn hiển thị kèm cảnh báo thiếu dữ liệu.

### 7.2. Tab **Xuất báo cáo**
1. Chọn **Báo cáo** (danh sách hiển thị theo vai trò của bạn), **Biểu mẫu**, **Định dạng** (PDF hoặc Excel), và bộ lọc nếu có (kỳ thu, trạng thái hoặc kỳ tháng `MM/YYYY`).
2. Bấm **Xuất báo cáo**, chọn nơi lưu.

| Báo cáo | Ai xuất được | Biểu mẫu |
| :--- | :--- | :--- |
| Thống kê thu phí | `ADMIN`, `ACCOUNTANT` | Mẫu chung; *Danh sách hộ còn nợ* |
| Báo cáo nhân khẩu tháng | `ADMIN`, `RESIDENT_MANAGER` | Mẫu chung; mẫu cơ quan chức năng |
| Biến động nhân khẩu tháng | `ADMIN`, `RESIDENT_MANAGER` | Mẫu chung; mẫu cơ quan chức năng |

**Mẫu chung** tự bỏ các cột dữ liệu cá nhân nhạy cảm. Chỉ file xuất theo mẫu cơ quan chức năng mới đủ thông tin định danh. Nếu mẫu đã chọn không có hoặc không phù hợp, hệ thống dùng mẫu chung. Mọi lần xuất đều được ghi nhật ký (ai, báo cáo gì, lúc nào).

---

## 8. Lịch công việc định kỳ gợi ý

**Đầu tháng**
- ☐ (Cán bộ dân cư) Duyệt hết đăng ký xe đang chờ và cập nhật xe đã ngừng gửi.
- ☐ (Admin) Kiểm tra chính sách giá còn hiệu lực cho tháng mới; nếu đổi giá, kết thúc chính sách cũ và tạo chính sách mới.
- ☐ (Kế toán) Tạo kỳ thu tháng (phí quản lý, dịch vụ, gửi xe) → **Mở kỳ** → **Sinh nghĩa vụ thu** → kiểm tra bản xem trước.
- ☐ (Kế toán) **Bảng kê & Thông báo** → xuất **Thông báo từng hộ** (PDF) để in và phát cho cư dân.

**Trong tháng**
- ☐ (Kế toán) Ghi nhận thanh toán cùng ngày nhận tiền; đối soát số tham chiếu chuyển khoản.
- ☐ (Cán bộ dân cư) Xem thẻ **Cảnh báo hết hạn** mỗi sáng, xử lý tạm trú/tạm vắng sắp hết hạn.
- ☐ (Cán bộ dân cư) Cập nhật ngay biến động: chuyển đến/đi, đổi chủ hộ, qua đời.

**Cuối tháng**
- ☐ (Kế toán) **Thống kê thu phí**; xuất danh sách hộ còn nợ để nhắc; **Đóng kỳ (CLOSED)** khi đã thu xong.
- ☐ (Cán bộ dân cư) **Báo cáo cư dân** kỳ vừa qua, xuất Excel/PDF lưu trữ và nộp cơ quan chức năng khi có yêu cầu.
- ☐ (Admin) Xem nhật ký các thao tác bất thường; khóa tài khoản nhân sự đã nghỉ.

**Định kỳ kỹ thuật:** sao lưu dữ liệu hằng ngày (bộ phận kỹ thuật), thử khôi phục định kỳ.

---

## 9. Quy tắc nghiệp vụ cần nhớ

| Lĩnh vực | Quy tắc |
| :--- | :--- |
| Tài khoản | Không đăng ký công khai; mỗi tài khoản một vai trò; luôn còn ≥ 1 `ADMIN` hoạt động; đổi mật khẩu lần đầu bắt buộc |
| Căn hộ | Mã duy nhất; diện tích > 0; **tối đa một hộ cư trú** tại một thời điểm; trạng thái Trống/Đang ở tự suy ra |
| Chủ hộ | Mỗi hộ một chủ hộ hiệu lực; mọi lần đổi đều có lịch sử; chủ hộ ≠ chủ sở hữu ≠ người thuê |
| Nhân khẩu | CCCD 12 số / CMND 9 số, không trùng; **không xóa**, chỉ chuyển đi / qua đời; người đã qua đời không phục hồi |
| Tạm trú / vắng | Tạm trú ≥ 30 ngày; tạm vắng > 3 tháng; không chồng thời gian |
| Chính sách giá | Không hard-code; không chồng hiệu lực; chỉ áp dụng cho nghĩa vụ sinh sau |
| Nghĩa vụ thu | Mỗi (kỳ, hộ, loại khoản thu) chỉ một khoản; lưu snapshot đơn giá/diện tích/biển số; chỉ sinh cho căn hộ có hộ đang cư trú; kỳ đóng không sinh thêm |
| Thanh toán | Một khoản nhiều giao dịch; thu vượt không bị từ chối (ghi phần vượt riêng); chuyển khoản phải có số tham chiếu duy nhất; **không xóa giao dịch**, chỉ hủy kèm lý do |
| Công nợ | Công nợ gắn với hộ tại thời điểm phát sinh, **không chuyển** sang hộ khác khi hộ đổi |
| Phí gửi xe | Chỉ tính xe đang hoạt động, đăng ký đã duyệt còn hiệu lực tại ngày bắt đầu kỳ, căn hộ có hộ cư trú; giá theo loại xe trong chính sách |
| Báo cáo | Chỉ đọc; mọi lần xuất ghi nhật ký; mẫu chung ẩn dữ liệu nhạy cảm |
| Bảo mật | Quyền kiểm tra ở máy chủ; CCCD mã hóa khi lưu; kế toán chỉ thấy CCCD dạng che |

---

## 10. Xử lý sự cố và câu hỏi thường gặp

### 10.1. Lỗi thường gặp

| Hiện tượng / thông báo | Nguyên nhân | Cách xử lý |
| :--- | :--- | :--- |
| Không kết nối được máy chủ | Backend chưa chạy, sai địa chỉ, mất mạng LAN | Kiểm tra máy chủ đang chạy; báo bộ phận kỹ thuật kiểm tra địa chỉ máy chủ; thử lại |
| Phiên đăng nhập hết hạn | Hết thời hạn phiên (mặc định 24 giờ), hoặc tài khoản vừa bị khóa/đổi mật khẩu | Đăng nhập lại (dữ liệu chưa lưu trên form sẽ mất) |
| Không thấy một tab cần dùng | Vai trò không có quyền | Xem bảng ở mục 2.4; nhờ `ADMIN` đổi vai trò nếu cần |
| "Bạn không có quyền thực hiện thao tác này" | Thao tác ngoài quyền của vai trò | Nhờ người có vai trò phù hợp làm |
| Tài khoản bị khóa tạm | Sai mật khẩu 5 lần | Chờ 15 phút hoặc nhờ `ADMIN` **Mở khóa 15p** |
| CCCD/CMND đã tồn tại | Cư dân đã có hồ sơ | Tra cứu hồ sơ hiện có và dùng lại; hệ thống hiển thị hồ sơ trùng để đối chiếu |
| Tạm trú dưới 30 ngày / tạm vắng không quá 3 tháng | Vi phạm ngưỡng của dự án | Chỉnh ngày kết thúc theo đúng ngưỡng |
| Căn hộ đã có hộ cư trú | Mỗi căn hộ chỉ một hộ hoạt động | Mở hộ hiện hành; nếu hộ cũ đã chuyển đi, **Kết thúc cư trú** trước |
| Không kết thúc được hộ / không chuyển đi được chủ hộ | Còn thành viên chưa xử lý, hoặc người đó là chủ hộ | Xử lý các thành viên còn lại; **Đổi chủ hộ** trước |
| Kế toán không sinh được nghĩa vụ | Kỳ chưa OPEN/đã CLOSED, hoặc chưa có chính sách giá hiệu lực | Mở kỳ; nhờ `ADMIN` cấu hình chính sách giá |
| Kỳ thu bị từ chối vì trùng | Đã có kỳ cùng khoản thu trùng thời gian | Chọn khoảng thời gian khác hoặc đóng kỳ cũ |
| Ghi nhận chuyển khoản bị từ chối | Thiếu hoặc trùng số tham chiếu | Nhập đúng số tham chiếu; nếu trùng, kiểm tra xem giao dịch đã được ghi chưa |
| Không hủy được giao dịch | Thiếu lý do, đã hủy rồi, hoặc kỳ đã đóng | Nhập lý do; với kỳ đã đóng thì không hủy được; liên hệ đầu mối kỹ thuật để được hướng dẫn xử lý |
| Hộ thiếu phí gửi xe | Xe chưa được duyệt, chưa hoạt động, hoặc căn hộ chưa có hộ cư trú tại ngày bắt đầu kỳ | Cán bộ dân cư duyệt đăng ký/kích hoạt xe; sinh lại nghĩa vụ cho hộ nếu chưa có thanh toán |
| File xuất không mở được | Đang mở file cùng tên, thiếu quyền ghi thư mục | Đóng file cũ hoặc lưu sang thư mục khác |
| Màn hình tải chậm | Truy vấn lớn | Thu hẹp điều kiện lọc; báo kỹ thuật nếu kéo dài |

### 10.2. Câu hỏi thường gặp
**Nhập nhầm dữ liệu thì làm gì?** Dùng **Sửa** nếu có. Thanh toán nhập nhầm thì **Hủy giao dịch** (có lý do) rồi nhập lại. Phần mềm cố ý không có nút xóa vĩnh viễn.

**Đổi đơn giá giữa tháng có ảnh hưởng khoản đã sinh không?** Không. Khoản đã sinh giữ giá cũ; giá mới chỉ áp dụng cho nghĩa vụ sinh sau ngày hiệu lực của chính sách mới.

**Cư dân chuyển đi nhưng còn nợ?** Vẫn kết thúc cư trú được. Công nợ giữ lại với hộ cũ và vẫn tra cứu được theo căn hộ hoặc theo hộ.

**Phần mềm có gửi thông báo cho cư dân không?** Không. Phần mềm xuất file PDF/Excel để BQT in và gửi thủ công. Cư dân không có tài khoản.

**Hai người cùng thu một khoản có bị lỗi không?** Hệ thống khóa kiểm tra đồng thời; người thứ hai sẽ được yêu cầu tải lại số liệu mới rồi nhập lại, tránh ghi đè.

**Ai thấy được số CCCD đầy đủ?** `ADMIN` và `RESIDENT_MANAGER` ở các màn hình cư dân. Kế toán chỉ thấy dạng che. File xuất theo *mẫu chung* không có CCCD.

**Làm sao biết ai đã sửa dữ liệu?** `ADMIN` mở tab **Nhật ký thao tác**, lọc theo tài khoản hoặc loại thao tác.

**Quên mật khẩu?** Nhờ `ADMIN` **Cấp lại mật khẩu**; bạn nhận mật khẩu tạm và phải đổi ngay khi đăng nhập.

---

## Phụ lục A — Thuật ngữ

| Thuật ngữ | Nghĩa |
| :--- | :--- |
| BQT | Ban quản trị chung cư BlueMoon |
| Căn hộ / Unit | Đơn vị không gian được quản lý (căn hộ, penthouse, kiot) |
| Hộ gia đình | Nhóm cư dân đang hoặc từng ở một căn hộ |
| Chủ hộ | Người đại diện của hộ gia đình; có lịch sử đổi chủ hộ |
| Chủ sở hữu | Người sở hữu căn hộ (có thể khác chủ hộ) |
| Đại diện thuê | Người đại diện khi căn hộ cho thuê |
| Nhân khẩu | Người sống trong hộ gia đình |
| Loại khoản thu | Một loại phí/đóng góp: phí dịch vụ, quản lý, gửi xe, đóng góp tự nguyện… |
| Chính sách phí | Quy định cách tính, đơn giá, chu kỳ, hiệu lực của một loại khoản thu |
| Kỳ thu | Đợt thu có thời gian và hạn nộp (ví dụ phí quản lý tháng 11/2026) |
| Nghĩa vụ thu | Số tiền một hộ phải nộp cho một loại khoản thu trong một kỳ |
| Snapshot | Bản chốt đơn giá, diện tích, biển số tại lúc sinh nghĩa vụ, không đổi về sau |
| Phiếu thu | Chứng từ cho mỗi lần ghi nhận thanh toán |
| Thanh toán vượt | Phần tiền nhận quá số còn nợ, được ghi riêng |
| Nhật ký thao tác | Bản ghi ai làm gì, lúc nào; chỉ xem, không sửa |
| Tạm trú / Tạm vắng | Ở tạm tại căn hộ / vắng mặt dài ngày (theo ngưỡng của dự án) |

## Phụ lục B — Ý nghĩa các trạng thái

| Đối tượng | Trạng thái | Ý nghĩa |
| :--- | :--- | :--- |
| Tài khoản | `ACTIVE` / `LOCKED` / `DISABLED` | Hoạt động / khóa tạm do sai mật khẩu / bị `ADMIN` vô hiệu |
| Hồ sơ nhân sự | `WORKING` / `ON_LEAVE` / `RESIGNED` | Đang làm / tạm nghỉ / đã nghỉ việc |
| Kỳ thu | `DRAFT` / `OPEN` / `CLOSED` | Nháp / đang thu, sinh được nghĩa vụ / đã đóng |
| Nghĩa vụ thu | `UNPAID` / `PARTIAL` / `PAID` / `CANCELLED` | Chưa đóng / còn thiếu / đã đóng đủ / đã hủy |
| Giao dịch | `POSTED` / `VOIDED` | Hợp lệ / đã hủy (có lý do, vẫn giữ bản ghi) |
| Đăng ký xe | `PENDING` / `APPROVED` / `REJECTED` / `CANCELLED` | Chờ duyệt / đã duyệt / từ chối / đã hủy |
| Phương tiện | `ACTIVE` / `INACTIVE` | Đang hoạt động (đủ điều kiện tính phí) / ngừng sử dụng |
| Nhân khẩu | Đang cư trú / `MOVED_OUT` / `DECEASED` | Còn ở / đã chuyển đi / đã qua đời |
| Hộ gia đình | Đang cư trú / `ENDED` | Còn ở / đã kết thúc cư trú |

## Phụ lục C — Thông tin hỗ trợ

*(Bộ phận bàn giao điền trước khi phát hành tài liệu.)*

| Nội dung | Liên hệ |
| :--- | :--- |
| Quản trị hệ thống (`ADMIN`) | Mai Hoàng Sơn — SĐT: _ |
| Hỗ trợ kỹ thuật / sao lưu | Đỗ Xuân Mạnh — SĐT: _ |
| Nhóm phát triển (lỗi phần mềm) | Nhóm 11 IT3180 |

*Tài liệu này mô tả phiên bản đã nghiệm thu. Khi hệ thống thay đổi chức năng, cập nhật lại các mục liên quan và tăng số phiên bản tài liệu.*
