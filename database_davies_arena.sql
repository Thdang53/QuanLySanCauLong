-- ============================================================
-- CƠ SỞ DỮ LIỆU HỆ THỐNG QUẢN LÝ SÂN CẦU LÔNG DAVIES ARENA (O2O)
-- Đầy đủ các bảng chuẩn hóa nghiệp vụ thực tế (kèm Khách vãng lai, VIP, Khuyến mãi, Nhật ký):
-- 1. Khách hàng (CUSTOMER) : khach    / 123456 (Nguyễn Minh Khang - 0901234567)
-- 2. Nhân viên 1 (STAFF)   : hungnv   / 123456 (Nguyễn Văn Hùng   - 0902222222 - Ca Sáng)
-- 3. Nhân viên 2 (STAFF)   : maitran  / 123456 (Trần Thị Mai      - 0904444444 - Ca Chiều)
-- 4. Nhân viên 3 (STAFF)   : namle    / 123456 (Lê Hoàng Nam      - 0905555555 - Ca Tối)
-- 5. Quản lý    (ADMIN)    : quanly   / 123456 (Chủ sân / Quản lý - 0903333333)
-- ============================================================

IF NOT EXISTS (SELECT name FROM sys.databases WHERE name = N'BadmintonDB')
BEGIN
    CREATE DATABASE BadmintonDB;
END
GO

ALTER DATABASE BadmintonDB SET AUTO_CLOSE OFF;
GO

USE BadmintonDB;
GO

IF OBJECT_ID('NHAT_KY_HE_THONG', 'U') IS NOT NULL DROP TABLE NHAT_KY_HE_THONG;
IF OBJECT_ID('KHUYEN_MAI', 'U') IS NOT NULL DROP TABLE KHUYEN_MAI;
IF OBJECT_ID('DANH_GIA_NHAN_VIEN', 'U') IS NOT NULL DROP TABLE DANH_GIA_NHAN_VIEN;
IF OBJECT_ID('HOA_DON', 'U') IS NOT NULL DROP TABLE HOA_DON;
IF OBJECT_ID('CHI_TIET_DICH_VU', 'U') IS NOT NULL DROP TABLE CHI_TIET_DICH_VU;
IF OBJECT_ID('DAT_SAN', 'U') IS NOT NULL DROP TABLE DAT_SAN;
IF OBJECT_ID('DICH_VU', 'U') IS NOT NULL DROP TABLE DICH_VU;
IF OBJECT_ID('SAN_CAU_LONG', 'U') IS NOT NULL DROP TABLE SAN_CAU_LONG;
IF OBJECT_ID('NGUOI_DUNG', 'U') IS NOT NULL DROP TABLE NGUOI_DUNG;
GO

-- 1. Bảng NGUOI_DUNG (tích hợp Điểm VIP: 0=Thành viên, 50=Bạc, 150=Vàng, 300=Kim cương)
CREATE TABLE NGUOI_DUNG (
    MaNguoiDung INT IDENTITY(1,1) PRIMARY KEY,
    TaiKhoan NVARCHAR(50) NOT NULL UNIQUE,
    SoDienThoai NVARCHAR(20) NOT NULL UNIQUE,
    HoTen NVARCHAR(100) NOT NULL,
    MatKhau NVARCHAR(100) NOT NULL,
    VaiTro NVARCHAR(20) NOT NULL CHECK (VaiTro IN ('CUSTOMER', 'STAFF', 'ADMIN')),
    DiemVIP INT NOT NULL DEFAULT 120
);

-- 2. Bảng SAN_CAU_LONG
CREATE TABLE SAN_CAU_LONG (
    MaSan INT IDENTITY(1,1) PRIMARY KEY,
    TenSan NVARCHAR(100) NOT NULL,
    MoTa NVARCHAR(200),
    GiaMoiGio INT NOT NULL DEFAULT 80000,
    TrangThai NVARCHAR(20) NOT NULL DEFAULT 'TRONG'
);

-- 3. Bảng DAT_SAN (hỗ trợ cả Đặt trước, Chuỗi cố định hàng tuần, Gia hạn phút và Khách vãng lai)
CREATE TABLE DAT_SAN (
    MaDatSan INT IDENTITY(101,1) PRIMARY KEY,
    MaSan INT NOT NULL FOREIGN KEY REFERENCES SAN_CAU_LONG(MaSan),
    MaNguoiDung INT NULL FOREIGN KEY REFERENCES NGUOI_DUNG(MaNguoiDung),
    NgayChoi NVARCHAR(20) NOT NULL DEFAULT CONVERT(NVARCHAR(10), GETDATE(), 23),
    GioBatDau INT NOT NULL DEFAULT 18,
    GioKetThuc INT NOT NULL DEFAULT 20,
    KhungGio NVARCHAR(80) NOT NULL,
    TienSanTamTinh INT NOT NULL DEFAULT 0,
    TienCoc30PhanTram INT NOT NULL DEFAULT 0,
    TrangThaiDatSan NVARCHAR(30) NOT NULL DEFAULT 'CHO_DUYET',
    MaChuoiCoDinh NVARCHAR(30) NULL,
    PhutGiaHan INT NOT NULL DEFAULT 0,
    LaKhachVangLai BIT NOT NULL DEFAULT 0,
    TenKhachVangLai NVARCHAR(100) NULL,
    SdtKhachVangLai NVARCHAR(20) NULL,
    TienTraTruoc INT NOT NULL DEFAULT 0
);

-- 4. Bảng DICH_VU
CREATE TABLE DICH_VU (
    MaDV INT IDENTITY(1,1) PRIMARY KEY,
    TenDV NVARCHAR(100) NOT NULL,
    DonGia INT NOT NULL,
    DonViTinh NVARCHAR(30) NOT NULL,
    SoLuongTon INT NOT NULL DEFAULT 0,
    DanhMuc NVARCHAR(20) NOT NULL DEFAULT 'drink'
);

-- 5. Bảng CHI_TIET_DICH_VU
CREATE TABLE CHI_TIET_DICH_VU (
    MaChiTiet INT IDENTITY(1,1) PRIMARY KEY,
    MaDatSan INT NOT NULL FOREIGN KEY REFERENCES DAT_SAN(MaDatSan),
    MaDV INT NOT NULL FOREIGN KEY REFERENCES DICH_VU(MaDV),
    SoLuong INT NOT NULL,
    DonGia INT NOT NULL
);

-- 6. Bảng HOA_DON (tách 3 nguồn thu + cờ khách vãng lai)
CREATE TABLE HOA_DON (
    MaHD INT IDENTITY(1,1) PRIMARY KEY,
    MaPhieu NVARCHAR(20) NOT NULL,
    MaDatSan INT NULL FOREIGN KEY REFERENCES DAT_SAN(MaDatSan),
    NgayLap NVARCHAR(20) NOT NULL DEFAULT CONVERT(NVARCHAR(10), GETDATE(), 23),
    TenSan NVARCHAR(50) NULL,
    TienSanThucTe INT NOT NULL DEFAULT 0,
    TienDichVu INT NOT NULL DEFAULT 0,
    TienCocDaTru INT NOT NULL DEFAULT 0,
    TienThuTaiQuay INT NOT NULL DEFAULT 0,
    TongThanhToan INT NOT NULL DEFAULT 0,
    LaKhachVangLai BIT NOT NULL DEFAULT 0,
    TenKhachHang NVARCHAR(100) NULL,
    SdtKhachHang NVARCHAR(20) NULL,
    ThoiGianLap DATETIME DEFAULT GETDATE(),
    NhanVienThu INT NULL FOREIGN KEY REFERENCES NGUOI_DUNG(MaNguoiDung)
);

-- 7. Bảng DANH_GIA_NHAN_VIEN (hỗ trợ Phản hồi của Chủ sân & Trạng thái xử lý khiếu nại)
CREATE TABLE DANH_GIA_NHAN_VIEN (
    MaDanhGia INT IDENTITY(1,1) PRIMARY KEY,
    MaHD INT NULL FOREIGN KEY REFERENCES HOA_DON(MaHD),
    MaKhachHang INT NULL FOREIGN KEY REFERENCES NGUOI_DUNG(MaNguoiDung),
    MaNhanVien INT NULL FOREIGN KEY REFERENCES NGUOI_DUNG(MaNguoiDung),
    SoSao INT NOT NULL CHECK (SoSao BETWEEN 1 AND 5),
    NoiDung NVARCHAR(500),
    PhanHoiChuSan NVARCHAR(500) NULL,
    DaXuLyKhieuNai BIT NOT NULL DEFAULT 0,
    ThoiGianDanhGia DATETIME DEFAULT GETDATE()
);

-- 8. Bảng KHUYEN_MAI
CREATE TABLE KHUYEN_MAI (
    MaKM INT IDENTITY(1,1) PRIMARY KEY,
    MaCode NVARCHAR(30) NOT NULL UNIQUE,
    PhanTramGiam INT NOT NULL,
    MoTa NVARCHAR(200),
    GioApDungTu INT NULL,
    GioApDungDen INT NULL,
    DangBat BIT NOT NULL DEFAULT 1,
    SoLanDaDung INT NOT NULL DEFAULT 0
);

-- 9. Bảng NHAT_KY_HE_THONG
CREATE TABLE NHAT_KY_HE_THONG (
    MaNhatKy INT IDENTITY(1,1) PRIMARY KEY,
    ThoiDiem NVARCHAR(40) NOT NULL,
    NguoiThucHien NVARCHAR(100) NOT NULL,
    VaiTro NVARCHAR(50) NOT NULL,
    HanhDong NVARCHAR(150) NOT NULL,
    ChiTiet NVARCHAR(500) NULL
);
GO

-- NẠP DỮ LIỆU BẢNG 1: NGUOI_DUNG
INSERT INTO NGUOI_DUNG (TaiKhoan, SoDienThoai, HoTen, MatKhau, VaiTro, DiemVIP)
VALUES
    (N'khach',   N'0901234567', N'Nguyễn Minh Khang', N'123456', N'CUSTOMER', 120),
    (N'hungnv',  N'0902222222', N'Nguyễn Văn Hùng',   N'123456', N'STAFF',    0),
    (N'maitran', N'0904444444', N'Trần Thị Mai',      N'123456', N'STAFF',    0),
    (N'namle',   N'0905555555', N'Lê Hoàng Nam',      N'123456', N'STAFF',    0),
    (N'quanly',  N'0903333333', N'Chủ sân / Quản lý', N'123456', N'ADMIN',    0),
    (N'tuanle',  N'0912345678', N'Lê Tuấn Kiệt',      N'123456', N'CUSTOMER', 60),
    (N'baotran', N'0987654321', N'Trần Quốc Bảo',     N'123456', N'CUSTOMER', 160);

-- NẠP DỮ LIỆU BẢNG 2: SAN_CAU_LONG
INSERT INTO SAN_CAU_LONG (TenSan, MoTa, GiaMoiGio, TrangThai)
VALUES
    (N'Sân 1', N'Ánh sáng chuẩn thi đấu quốc tế', 80000, N'TRONG'),
    (N'Sân 2', N'Gần quầy nước, thoáng mát',      80000, N'DA_DAT'),
    (N'Sân 3', N'Thảm mới chống trượt cao cấp',   80000, N'DANG_CHOI'),
    (N'Sân 4', N'Khu vực yên tĩnh, trần cao',     80000, N'TRONG'),
    (N'Sân 5', N'Hệ thống đèn LED chống chói',    80000, N'TRONG'),
    (N'Sân 6', N'Đang bảo trì thay lưới & thảm',  80000, N'BAO_TRI');

-- NẠP DỮ LIỆU BẢNG 3: DAT_SAN
DECLARE @TodayIso NVARCHAR(20) = CONVERT(NVARCHAR(10), GETDATE(), 23);
INSERT INTO DAT_SAN (MaSan, MaNguoiDung, NgayChoi, GioBatDau, GioKetThuc, KhungGio, TienSanTamTinh, TienCoc30PhanTram, TrangThaiDatSan)
VALUES
    (2, 1, @TodayIso, 19, 21, @TodayIso + N' • 19:00 - 21:00 (2 giờ)', 160000, 48000, N'DA_COC'),
    (3, 1, @TodayIso, 17, 19, @TodayIso + N' • 17:00 - 19:00 (2 giờ)', 160000, 48000, N'DANG_CHOI'),
    (4, 1, @TodayIso, 8,  10, @TodayIso + N' • 08:00 - 10:00 (2 giờ)', 160000, 48000, N'HOAN_THANH');

-- NẠP DỮ LIỆU BẢNG 4: DICH_VU
INSERT INTO DICH_VU (TenDV, DonGia, DonViTinh, SoLuongTon, DanhMuc)
VALUES
    (N'Nước suối Aquafina',     10000, N'Chai', 50,  N'drink'),
    (N'Nước chanh muối Revive', 15000, N'Chai', 40,  N'drink'),
    (N'Quả cầu lông Hải Yến',   20000, N'Quả',  100, N'gear'),
    (N'Thuê vợt Yonex',         30000, N'Cây',  15,  N'gear');

-- NẠP DỮ LIỆU BẢNG 5: CHI_TIET_DICH_VU
INSERT INTO CHI_TIET_DICH_VU (MaDatSan, MaDV, SoLuong, DonGia)
VALUES
    (102, 1, 2, 10000),
    (103, 2, 1, 15000);

-- NẠP DỮ LIỆU BẢNG 6: HOA_DON
INSERT INTO HOA_DON (MaPhieu, MaDatSan, NgayLap, TenSan, TienSanThucTe, TienDichVu, TienCocDaTru, TienThuTaiQuay, TongThanhToan, TenKhachHang, SdtKhachHang, NhanVienThu)
VALUES
    (N'HD0001', 103, @TodayIso, N'Sân 4', 160000, 15000, 48000, 112000, 175000, N'Nguyễn Minh Khang', N'0901234567', 2);

-- NẠP DỮ LIỆU BẢNG 7: DANH_GIA_NHAN_VIEN
INSERT INTO DANH_GIA_NHAN_VIEN (MaHD, MaKhachHang, MaNhanVien, SoSao, NoiDung)
VALUES
    (1, 1, 2, 5, N'Anh Hùng hỗ trợ rất nhiệt tình, sân sạch.');

-- NẠP DỮ LIỆU BẢNG 8: KHUYEN_MAI
INSERT INTO KHUYEN_MAI (MaCode, PhanTramGiam, MoTa, GioApDungTu, GioApDungDen, DangBat)
VALUES
    (N'DAVIES10', 10, N'Giảm 10% tiền sân', NULL, NULL, 1),
    (N'TRUA20',   20, N'Giảm 20% giờ trưa 11–14h', 11, 14, 1),
    (N'CHAOBAN',  15, N'Giảm 15% cho khách mới', NULL, NULL, 0);

-- NẠP DỮ LIỆU BẢNG 9: NHAT_KY_HE_THONG
INSERT INTO NHAT_KY_HE_THONG (ThoiDiem, NguoiThucHien, VaiTro, HanhDong, ChiTiet)
VALUES
    (CONVERT(NVARCHAR(20), GETDATE(), 120), N'Chủ sân / Quản lý', N'Chủ sân', N'Khởi tạo hệ thống', N'Tạo 6 sân chuẩn, giá 80.000đ/giờ');
GO

SELECT COUNT(*) AS SoNguoiDung FROM NGUOI_DUNG;
SELECT COUNT(*) AS SoSan FROM SAN_CAU_LONG;
SELECT COUNT(*) AS SoDonDatSan FROM DAT_SAN;
SELECT COUNT(*) AS SoMatHangKho FROM DICH_VU;
GO
