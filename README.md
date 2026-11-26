# 🏸 Davies Arena — Hệ Thống Quản Lý & Đặt Sân Cầu Lông O2O

**Davies Arena** là giải pháp phần mềm quản lý và đặt sân cầu lông theo mô hình **O2O (Online-to-Offline)** trên nền tảng **Android Native (Java)** tích hợp cơ sở dữ liệu **Microsoft SQL Server (`BadmintonDB`)**. Hệ thống kết nối xuyên suốt 3 phân hệ **Khách hàng — Nhân viên trực quầy — Chủ sân / Quản lý** trong thời gian thực.

---

## ✨ Tính Năng Nổi Bật

- **Thanh toán VietQR chuẩn EMVCo Napas247 thật 100%:** Tự động sinh chuỗi payload EMVCo với thuật toán kiểm tra `CRC-16/CCITT-FALSE` chuẩn ngân hàng Việt Nam (MB Bank, Vietcombank, Techcombank, VietinBank, BIDV, ACB, VPBank, TPBank) và render trực tiếp mã QR qua thư viện **ZXing Core**, cho phép quét thanh toán thật trên mọi ứng dụng Mobile Banking.
- **Lưới đặt sân 16 khung giờ (06:00 – 22:00) trên 6 sân tiêu chuẩn & VIP:** Tự động tính giá linh hoạt theo khung giờ (Giờ thường / Giờ cao điểm / Cuối tuần), loại sân (Sân Tiêu chuẩn / Sân VIP thảm Yonex), chiết khấu hạng thành viên VIP và mã giảm giá (Voucher).
- **12 Luồng Nghiệp Vụ O2O khép kín:** Đáp ứng trọn vẹn từ đặt sân lẻ, đặt lịch cố định theo tuần/tháng, danh sách chờ (Waitlist), khách vãng lai (Walk-in tại quầy), gia hạn giờ chơi tại sân, đổi sân khẩn cấp, bán hàng POS & quản lý kho, đến đối soát ca trực và xuất báo cáo **CSV / PDF (HTML Print)**.
- **Giao diện hiện đại & Trải nghiệm mượt mà:** Hỗ trợ chuyển đổi **Chế độ Sáng / Tối (Light / Dark Mode)**, hộp thoại thông báo theo ngữ cảnh (`UiPopupHelper`) và **Chat 2 chiều** giữa Khách hàng – Nhân viên ngay trong ứng dụng.

---

## 🛠️ Công Nghệ Sử Dụng (Tech Stack)

| Thành phần | Công nghệ / Thư viện |
| :--- | :--- |
| **Mobile App** | Android Native (`Java`, Android SDK 33/34, Material Design Components) |
| **Mã QR Thanh toán** | `com.google.zxing:core:3.5.2` + Chuẩn `EMVCo Napas247 VietQR` (CRC-16) |
| **Backend API Bridge** | Java HTTP Server (`SqlServerBackend.java` - Port `8080`, hỗ trợ UTF-8 toàn diện) |
| **Cơ sở dữ liệu** | Microsoft SQL Server (`BadmintonDB` trên `.\SQLEXPRESS` hoặc Default Instance) |
| **Xuất báo cáo** | Trình xuất báo cáo doanh thu & hóa đơn định dạng `.CSV` (UTF-8 BOM) và `.HTML / PDF` |

---

## 📱 Chi Tiết 3 Phân Hệ Chức Năng

### 1. Phân hệ Khách Hàng (`CUSTOMER` — 4 Tab)
- **Tab Đặt sân:**
  - Chọn ngày trực quan, xem sơ đồ **6 sân × 16 khung giờ (06:00 – 22:00)** theo trạng thái thời gian thực (*Trống, Đã đặt, Đang chơi, Bảo trì*).
  - Hỗ trợ **Đặt lịch cố định** (lặp lại theo thứ trong tuần, 2–8 tuần, giảm thêm 10%).
  - Đăng ký **Danh sách chờ (Waitlist)** khi khung giờ mong muốn đã kín sân.
  - Chọn mua trước nước uống, ống cầu, thuê vợt kèm theo đơn đặt sân.
- **Tab Lịch của tôi:**
  - Theo dõi trạng thái đơn (*Chờ duyệt, Đã xác nhận, Đang chơi, Hoàn thành, Đã hủy*).
  - Hiển thị mã **VietQR động** theo đúng số tiền của từng đơn để thanh toán chuyển khoản.
  - Yêu cầu **Gia hạn thêm giờ chơi (+1h / +2h)** ngay khi đang trên sân.
  - Gửi **Đánh giá sao (1–5 ⭐)** và nhận xét chất lượng sân/nhân viên sau khi hoàn thành.
- **Tab Nước & Phụ kiện:**
  - Đặt mua nước giải khát (Revive, Nước suối, Pocari) và phụ kiện cầu lông giao tận sân đang chơi.
- **Tab Hồ sơ cá nhân:**
  - Tích lũy chi tiêu tự động nâng hạng thành viên: **Đồng (0%) → Bạc (-5%) → Vàng (-10%)**.
  - Kho **Mã giảm giá (Voucher)** (`WELCOME20`, `VIP50`, `WEEKEND15`).
  - **Chat trực tuyến 2 chiều** với nhân viên trực quầy.

### 2. Phân hệ Nhân Viên Trực Quầy (`STAFF` — 4 Tab)
- **Tab Lịch trực:**
  - Xem lịch phân ca 7 ngày trong tuần (*Ca Sáng 06:00–14:00, Ca Chiều 14:00–18:00, Ca Tối 18:00–22:00*).
  - Gửi yêu cầu xin đổi ca với đồng nghiệp và theo dõi trạng thái Quản lý duyệt.
- **Tab Duyệt đơn & Điều phối sân:**
  - Xác nhận tiền cọc/thanh toán, **Check-in nhận sân** và **Hoàn thành & Thu tiền**.
  - **Tạo đơn Walk-in (Khách vãng lai đến trực tiếp tại quầy):** Chọn sân trống, nhập thông tin khách, hỗ trợ thu tiền trước (Tiền mặt hoặc hiển thị mã VietQR tại quầy) hoặc thu sau khi chơi xong.
  - **Đổi sân khẩn cấp:** Chuyển khách sang sân trống khác khi sân hiện tại gặp sự cố kỹ thuật.
  - **Gia hạn giờ chơi tại quầy:** Kiểm tra xung đột giờ tự động và cộng thêm giờ chơi cho khách.
- **Tab Bán nước & Tồn kho (POS):**
  - Bán lẻ đồ uống/phụ kiện tại quầy (chọn khách theo sân hoặc khách lẻ, chọn Tiền mặt/Chuyển khoản).
  - Cảnh báo mặt hàng **Sắp hết kho (< 20 sản phẩm)** và nhập thêm hàng bổ sung vào kho.
- **Tab Bàn giao ca:**
  - Tự động tổng hợp doanh thu trong ca (Tiền mặt tại két vs. Chuyển khoản VietQR).
  - Nhập tiền mặt thực đếm, tự động tính chênh lệch và gửi biên bản bàn giao ca lên Chủ sân.

### 3. Phân hệ Chủ Sân / Quản Lý (`ADMIN` — 4 Tab)
- **Tab Doanh thu & Cấu hình:**
  - Biểu đồ doanh thu trực quan cả tháng (01/11 – 30/11), nhấn vào từng ngày để xem danh sách hóa đơn chi tiết.
  - **Xuất báo cáo Doanh thu & Hóa đơn** ra file **Excel CSV** hoặc **Báo cáo PDF/HTML**.
  - **Cấu hình Bảng giá linh hoạt** (Giờ thường, Giờ cao điểm 17h–21h, Phụ thu cuối tuần, Phụ thu sân VIP).
  - **Cấu hình tài khoản ngân hàng nhận tiền VietQR** và quản lý chiến dịch **Voucher khuyến mãi**.
- **Tab Nhân sự & Nhật ký:**
  - Quản lý danh sách nhân viên, bảng phân công ca trực cả tuần và duyệt yêu cầu đổi ca.
  - **Nhật ký hoạt động hệ thống (Audit Log)** ghi vết mọi thao tác quan trọng theo thời gian thực.
- **Tab Xếp hạng & Đánh giá:**
  - Bảng xếp hạng uy tín nhân viên dựa trên số ca hoàn thành, doanh thu phụ trách và điểm đánh giá từ khách hàng.
  - Thống kê chi tiết các phản hồi, đánh giá sao của khách hàng sau khi trải nghiệm.
- **Tab Tổng quan & Sơ đồ nhiệt (Heatmap):**
  - **Biểu đồ nhiệt (Heatmap) mật độ lấp đầy sân** theo các khung giờ Sáng / Chiều / Tối từ Thứ 2 đến Chủ Nhật.
  - Quản lý trạng thái 6 sân cầu lông (Mở sân / Chuyển sang chế độ Bảo trì định kỳ).

---

## 📂 Cấu Trúc Thư Mục Dự Án

```text
QuanLySanCauLong/
├── AndroidApp/                                # Dự án Android Studio (Java)
│   ├── app/
│   │   ├── build.gradle                       # Cấu hình dependencies (AppCompat, Material, ZXing)
│   │   └── src/main/
│   │       ├── AndroidManifest.xml            # Khai báo quyền & các Activity chính
│   │       ├── java/com/example/androidapp/
│   │       │   ├── LoginActivity.java         # Màn hình Đăng nhập kết nối SQL Server
│   │       │   ├── RegisterActivity.java      # Màn hình Đăng ký tài khoản khách hàng
│   │       │   ├── DaviesArenaActivity.java   # Màn hình điều khiển chính (Khách hàng / Nhân viên / Chủ sân)
│   │       │   ├── AdminPanelRenderer.java    # Bộ dựng giao diện nâng cao cho Quản lý & Nhân viên
│   │       │   ├── UiPopupHelper.java         # Hệ thống Dialog thông báo theo ngữ cảnh
│   │       │   ├── adapter/                   # Các Adapter hiển thị danh sách sân, lịch, cửa hàng, BXH
│   │       │   └── model/
│   │       │       ├── DataStore.java         # Kho dữ liệu trung tâm & đồng bộ trạng thái O2O
│   │       │       ├── SqlServerHelper.java   # Client kết nối bất đồng bộ tới Backend SQL Server
│   │       │       ├── VietQrGenerator.java   # Bộ sinh mã QR EMVCo Napas247 & CRC-16 chuẩn ngân hàng
│   │       │       ├── ReportExportHelper.java# Bộ xuất báo cáo doanh thu ra CSV & PDF/HTML
│   │       │       ├── LichDatSan.java        # Model đơn đặt sân, thanh toán & dịch vụ đi kèm
│   │       │       ├── SanCauLong.java        # Model thông tin sân cầu lông
│   │       │       ├── DichVuKho.java         # Model mặt hàng nước uống, cầu, phụ kiện tồn kho
│   │       │       └── NhanVienUyTin.java     # Model đánh giá & xếp hạng nhân viên
│   │       └── res/
│   │           ├── drawable/                  # Hệ thống Vector Icons, Badges, Gradients & Backgrounds
│   │           ├── drawable-nodpi/            # Hình ảnh minh họa sân cầu lông, avatar & sản phẩm
│   │           ├── layout/                    # Giao diện XML (Login, Register, DaviesArena, Cards)
│   │           └── values/                    # Bảng màu (Colors) & Giao diện (Themes)
├── BackendServer/
│   └── SqlServerBackend.java                  # HTTP Backend Server (Port 8080) kết nối SQL Server qua sqlcmd
├── database_davies_arena.sql                  # Script khởi tạo CSDL BadmintonDB & dữ liệu mẫu đầy đủ
└── README.md                                  # Tài liệu hướng dẫn chi tiết dự án
```

---

## 🔑 Tài Khoản Đăng Nhập Mặc Định

Tất cả các tài khoản mặc định trong hệ thống đều sử dụng chung mật khẩu: **`123456`**

| Vai trò | Tên đăng nhập (`Username`) | Họ và tên | Ghi chú / Ca trực |
| :--- | :--- | :--- | :--- |
| **Khách hàng** | `khach` | Nguyễn Minh Khang | Hạng Bạc / Tích điểm & Đặt sân |
| **Nhân viên 1** | `hungnv` | Nguyễn Văn Hùng | Phụ trách Ca Sáng (06:00 – 14:00) |
| **Nhân viên 2** | `maitran` | Trần Thị Mai | Phụ trách Ca Chiều (14:00 – 18:00) |
| **Nhân viên 3** | `namle` | Lê Hoàng Nam | Phụ trách Ca Tối (18:00 – 22:00) |
| **Chủ sân / Quản lý** | `quanly` | Quản Lý Sân | Toàn quyền cấu hình & Báo cáo doanh thu |

*(Bạn cũng có thể đăng ký tài khoản khách hàng mới ngay tại màn hình **Đăng ký** trên ứng dụng — dữ liệu sẽ được lưu trực tiếp vào bảng `NGUOI_DUNG` trong SQL Server).*

---

## 🚀 Hướng Dẫn Cài Đặt & Khởi Chạy

### Bước 1: Khởi tạo Cơ sở dữ liệu SQL Server
1. Mở **SQL Server Management Studio (SSMS)** (kết nối vào `.\SQLEXPRESS` hoặc `localhost`).
2. Mở file [`database_davies_arena.sql`](./database_davies_arena.sql) và nhấn **Execute (F5)**.
   - Script sẽ tự động tạo database **`BadmintonDB`** cùng đầy đủ các bảng: `NGUOI_DUNG`, `SAN_CAU_LONG`, `DICH_VU_KHO`, `LICH_DAT_SAN`, `CHI_TIET_DICH_VU_DAT`, `CA_TRUC_NHAN_VIEN`, `DANH_GIA_KHACH_HANG` và dữ liệu mẫu.

### Bước 2: Chạy Backend Server kết nối SQL Server
Mở terminal (PowerShell / CMD) tại thư mục `BackendServer` và chạy:

```powershell
cd BackendServer
javac -encoding UTF-8 SqlServerBackend.java
java "-Dfile.encoding=UTF-8" SqlServerBackend
```
- Backend sẽ tự động dò tìm SQL Server Instance (`.\SQLEXPRESS` hoặc `localhost`), tự động khởi tạo `BadmintonDB` nếu chưa có và lắng nghe tại địa chỉ `http://0.0.0.0:8080`.

### Bước 3: Biên dịch & Chạy ứng dụng Android
1. Mở thư mục **`AndroidApp`** bằng **Android Studio** (hoặc dùng dòng lệnh Gradle).
2. Nếu chạy qua terminal:
   ```powershell
   cd AndroidApp
   .\gradlew.bat assembleDebug
   ```
3. Cài đặt và chạy trên máy ảo Android Emulator (kết nối tự động qua `10.0.2.2:8080`) hoặc thiết bị thật cùng mạng Wi-Fi.
