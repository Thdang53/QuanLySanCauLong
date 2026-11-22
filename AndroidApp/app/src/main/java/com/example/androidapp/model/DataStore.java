package com.example.androidapp.model;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Dữ liệu đồng bộ với 7 bảng trong SQL Server (.\SQL2025 -> BadmintonDB)
 * theo thời gian thực (Real-time system date) và tách riêng 3 tài khoản nhân viên.
 */
public class DataStore {
    public static ArrayList<SanCauLong> listSan = new ArrayList<>();
    public static ArrayList<LichDatSan> listLichDat = new ArrayList<>();
    public static ArrayList<DichVuKho> listDichVu = new ArrayList<>();
    public static ArrayList<NhanVienUyTin> listNhanVien = new ArrayList<>();
    public static ArrayList<ReviewItem> listReview = new ArrayList<>();

    public static ArrayList<DailyRevenueRecord> listDoanhThuThang = new ArrayList<>();
    private static final Map<String, DailyRevenueRecord> customDateMap = new HashMap<>();

    public static ArrayList<ShiftDaySchedule> listLichPhanCa = new ArrayList<>();
    public static ArrayList<DonGoiDichVu> listDonDichVu = new ArrayList<>();
    public static ArrayList<ThongBaoItem> listThongBao = new ArrayList<>();
    public static String currentCustomerPhone = "0901234567";
    public static String currentCustomerCode = "231A010065";
    public static String currentCustomerClass = "VIP-2901";
    private static int nextServiceOrderId = 102;

    // Ngày hiện tại theo thời gian thực
    public static int getRealTodayDay() {
        return Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
    }

    public static int getRealTodayMonth() {
        return Calendar.getInstance().get(Calendar.MONTH) + 1;
    }

    public static int getRealTodayYear() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    public static int getRealTodayMondayIdx() {
        int dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK); // SUNDAY=1, MONDAY=2..SATURDAY=7
        return (dow == Calendar.SUNDAY) ? 6 : (dow - Calendar.MONDAY);
    }

    public static String getRealTodayDateStr() {
        return String.format(Locale.US, "%02d/%02d/%04d",
                getRealTodayDay(), getRealTodayMonth(), getRealTodayYear());
    }

    public static String getRealTodayCodePrefix() {
        return String.format(Locale.US, "HD-%02d%02d-",
                getRealTodayDay(), getRealTodayMonth());
    }

    public static class ThongBaoItem {
        public String tieuDe;
        public String nguoiGui;
        public String ngayGui;
        public String noiDungChiTiet;
        public boolean chuaDoc;

        public ThongBaoItem(String tieuDe, String nguoiGui, String ngayGui, String noiDungChiTiet, boolean chuaDoc) {
            this.tieuDe = tieuDe;
            this.nguoiGui = nguoiGui;
            this.ngayGui = ngayGui;
            this.noiDungChiTiet = noiDungChiTiet;
            this.chuaDoc = chuaDoc;
        }
    }

    public static class DonGoiDichVu {
        public String maDon;
        public int bookingId;
        public int maSan;
        public String tenSan;
        public String thoiGianGoi;
        public String chiTietMon;
        public String ghiChu;
        public int tongTien;
        public String trangThai; // "CHO_GIAO", "DA_GIAO"
        public boolean daTraQR = false;
        public Map<Integer, Integer> itemQuantities = new HashMap<>();

        public DonGoiDichVu(String maDon, int bookingId, int maSan, String tenSan,
                            String thoiGianGoi, String chiTietMon, String ghiChu,
                            int tongTien, String trangThai) {
            this(maDon, bookingId, maSan, tenSan, thoiGianGoi, chiTietMon, ghiChu, tongTien, trangThai, false);
        }

        public DonGoiDichVu(String maDon, int bookingId, int maSan, String tenSan,
                            String thoiGianGoi, String chiTietMon, String ghiChu,
                            int tongTien, String trangThai, boolean daTraQR) {
            this.maDon = maDon;
            this.bookingId = bookingId;
            this.maSan = maSan;
            this.tenSan = tenSan;
            this.thoiGianGoi = thoiGianGoi;
            this.chiTietMon = chiTietMon;
            this.ghiChu = ghiChu;
            this.tongTien = tongTien;
            this.trangThai = trangThai;
            this.daTraQR = daTraQR;
        }
    }

    public static String nextServiceOrderCode() {
        return "DV-" + (nextServiceOrderId++);
    }

    // Doanh thu đã chốt sang Quản lý của ngày hôm nay (chỉ giữ 2 đơn thực tế khớp với SQL Server để dễ đối chiếu)
    public static int doanhThuCocQR = 96000;
    public static int doanhThuTaiQuay = 112000;
    public static int doanhThuDichVu = 15000;

    // Doanh thu tạm tính trong ca trực hiện tại của Nhân viên (Khi bấm Kết ca mới chuyển sang Quản lý)
    public static int caHienTaiCocQR = 0;
    public static int caHienTaiTaiQuay = 0;
    public static int caHienTaiDichVu = 0;
    public static int caHienTaiSoDon = 0;
    public static boolean daKetCaHomNay = false;
    public static String lichSuKetCaGanNhat = "Chưa chốt ca hôm nay";
    public static ArrayList<HoaDonChiTiet> listHoaDonCaHienTai = new ArrayList<>();

    public static int getTongDoanhThuCaHienTai() {
        return caHienTaiCocQR + caHienTaiTaiQuay + caHienTaiDichVu;
    }

    public static int chotKetCaChuyenAdmin(String tenNhanVienKetCa, String tenCa) {
        int totalShift = getTongDoanhThuCaHienTai();
        if (totalShift <= 0 && listHoaDonCaHienTai.isEmpty()) {
            return 0;
        }
        doanhThuCocQR += caHienTaiCocQR;
        doanhThuTaiQuay += caHienTaiTaiQuay;
        doanhThuDichVu += caHienTaiDichVu;

        DailyRevenueRecord today = getTodayRevenueRecord();
        today.soDonHoanThanh += caHienTaiSoDon;
        for (int i = listHoaDonCaHienTai.size() - 1; i >= 0; i--) {
            today.danhSachHoaDon.add(0, listHoaDonCaHienTai.get(i));
        }

        lichSuKetCaGanNhat = "Đã kết " + tenCa + " (" + tenNhanVienKetCa + ") • Đã bàn giao "
                + String.format(Locale.US, "%,d", totalShift).replace(',', '.') + "đ sang Quản lý";
        caHienTaiCocQR = 0;
        caHienTaiTaiQuay = 0;
        caHienTaiDichVu = 0;
        caHienTaiSoDon = 0;
        listHoaDonCaHienTai.clear();
        daKetCaHomNay = true;
        return totalShift;
    }

    public static long startTimeSan3 = System.currentTimeMillis() - (18 * 60 + 10) * 1000L;
    private static int nextBookingId = 105;

    public static class ReviewItem {
        public int staffIndex;
        public String staffName;
        public String customerName;
        public int stars;
        public String comment;
        public String[] chips;
        public boolean resolved = false;
        public String adminNote = "";

        public ReviewItem(int staffIndex, String staffName, String customerName, int stars, String comment, String[] chips) {
            this.staffIndex = staffIndex;
            this.staffName = staffName;
            this.customerName = customerName;
            this.stars = stars;
            this.comment = comment;
            this.chips = chips;
        }
    }

    public static class ShiftDaySchedule {
        public String thu;          // "T2" .. "CN"
        public String tenThuDayDu;  // "Thứ Hai" .. "Chủ Nhật"
        public String nvCaSang;     // 06:00 - 12:00
        public String nvCaChieu;    // 12:00 - 17:00
        public String nvCaToi;      // 17:00 - 22:00
        public String ghiChuCa;

        public ShiftDaySchedule(String thu, String tenThuDayDu, String nvCaSang, String nvCaChieu, String nvCaToi, String ghiChuCa) {
            this.thu = thu;
            this.tenThuDayDu = tenThuDayDu;
            this.nvCaSang = nvCaSang;
            this.nvCaChieu = nvCaChieu;
            this.nvCaToi = nvCaToi;
            this.ghiChuCa = ghiChuCa;
        }
    }

    public static class HoaDonChiTiet {
        public String maHoaDon;
        public String ngay;
        public String tenSan;
        public String khungGio;
        public String tenKhach;
        public String sdtKhach;
        public String nhanVienThu;
        public String caTruc;
        public int tienCocQR;
        public int tienThuTaiQuay;
        public int tienDichVu;
        public String chiTietDichVu;
        public String trangThai; // "HOAN_THANH" hoặc "DA_COC"

        public HoaDonChiTiet(String maHoaDon, String ngay, String tenSan, String khungGio,
                             String tenKhach, String sdtKhach, String nhanVienThu, String caTruc,
                             int tienCocQR, int tienThuTaiQuay, int tienDichVu,
                             String chiTietDichVu, String trangThai) {
            this.maHoaDon = maHoaDon;
            this.ngay = ngay;
            this.tenSan = tenSan;
            this.khungGio = khungGio;
            this.tenKhach = tenKhach;
            this.sdtKhach = sdtKhach;
            this.nhanVienThu = nhanVienThu;
            this.caTruc = caTruc;
            this.tienCocQR = tienCocQR;
            this.tienThuTaiQuay = tienThuTaiQuay;
            this.tienDichVu = tienDichVu;
            this.chiTietDichVu = chiTietDichVu;
            this.trangThai = trangThai;
        }

        public int getTongThu() {
            return tienCocQR + tienThuTaiQuay + tienDichVu;
        }
    }

    public static class DailyRevenueRecord {
        public int dayOfMonth;
        public int month;
        public int year;
        public String thu;
        public String ngayNgan;
        public String ngayDayDu;
        public int tienCocQR;
        public int tienTaiQuay;
        public int tienDichVu;
        public int soDonHoanThanh;
        public ArrayList<HoaDonChiTiet> danhSachHoaDon = new ArrayList<>();

        public DailyRevenueRecord(int dayOfMonth, int month, int year, String thu,
                                  int tienCocQR, int tienTaiQuay, int tienDichVu, int soDonHoanThanh) {
            this.dayOfMonth = dayOfMonth;
            this.month = month;
            this.year = year;
            this.thu = thu;
            this.ngayNgan = String.format(Locale.US, "%02d/%02d", dayOfMonth, month);
            this.ngayDayDu = String.format(Locale.US, "%02d/%02d/%04d", dayOfMonth, month, year);
            this.tienCocQR = tienCocQR;
            this.tienTaiQuay = tienTaiQuay;
            this.tienDichVu = tienDichVu;
            this.soDonHoanThanh = soDonHoanThanh;
        }

        public int getTongDoanhThu() {
            return tienCocQR + tienTaiQuay + tienDichVu;
        }
    }

    public static void initIfEmpty() {
        if (!listSan.isEmpty()) return;

        String todayStr = getRealTodayDateStr();

        // 1. Bảng SAN_CAU_LONG: 6 sân cầu lông khớp với SQL Server
        listSan.add(new SanCauLong(1, "Sân 1", "Ánh sáng chuẩn thi đấu quốc tế", 80000, 4.9, "TRONG"));
        listSan.add(new SanCauLong(2, "Sân 2", "Gần quầy nước, thoáng mát", 80000, 4.8, "DA_DAT"));
        listSan.add(new SanCauLong(3, "Sân 3", "Thảm mới chống trượt cao cấp", 80000, 5.0, "DANG_CHOI"));
        listSan.add(new SanCauLong(4, "Sân 4", "Khu vực yên tĩnh, trần cao", 80000, 4.7, "TRONG"));
        listSan.add(new SanCauLong(5, "Sân 5", "Hệ thống đèn LED chống chói", 80000, 4.8, "TRONG"));
        listSan.add(new SanCauLong(6, "Sân 6", "Đang bảo trì thay lưới & thảm", 80000, 4.6, "BAO_TRI"));

        // 2. Bảng DAT_SAN: 4 đơn mẫu theo đúng ngày thực tế hôm nay khớp với SQL Server để test đủ mọi chức năng
        listLichDat.add(new LichDatSan(1, 2, "Sân 2", "Nguyễn Minh Khang", "0901234567",
                "19:00", todayStr + " • 19:00 - 21:00 (2 giờ)", 160000, 48000, 0, "DA_COC", "Nguyễn Văn Hùng", false));

        LichDatSan playingSan3 = new LichDatSan(2, 3, "Sân 3", "Trần Quốc Bảo", "0987654321",
                "17:00", todayStr + " • 17:00 - 19:00 (2 giờ)", 160000, 48000, 20000, "DANG_CHOI", "Nguyễn Văn Hùng", false);
        playingSan3.setStartTimeMillis(startTimeSan3);
        playingSan3.setChiTietDichVu("2× Nước suối Aquafina");
        listLichDat.add(playingSan3);

        LichDatSan completedSan4 = new LichDatSan(3, 4, "Sân 4", "Nguyễn Minh Khang", "0901234567",
                "08:00", todayStr + " • 08:00 - 10:00 (2 giờ)", 160000, 48000, 15000, "HOAN_THANH", "Nguyễn Văn Hùng", false);
        completedSan4.setChiTietDichVu("1× Nước chanh muối Revive");
        listLichDat.add(completedSan4);

        listLichDat.add(new LichDatSan(4, 1, "Sân 1", "Lê Tuấn Kiệt", "0912345678",
                "20:00", todayStr + " • 20:00 - 22:00 (2 giờ)", 160000, 48000, 0, "CHO_DUYET", "Nguyễn Văn Hùng", false));

        // 3. Bảng DICH_VU: 4 mặt hàng nước uống & phụ kiện cầu lông trong kho
        listDichVu.add(new DichVuKho(1, "Nước suối Aquafina", 10000, "Chai", 50, "💧"));
        listDichVu.add(new DichVuKho(2, "Nước chanh muối Revive", 15000, "Chai", 40, "🍋"));
        listDichVu.add(new DichVuKho(3, "Quả cầu lông Hải Yến", 20000, "Quả", 100, "🏸"));
        listDichVu.add(new DichVuKho(4, "Thuê vợt Yonex", 30000, "Cây", 15, "🎾"));

        // 4. Bảng DANH_GIA_NHAN_VIEN: 3 nhân viên với 3 tài khoản riêng (hungnv, maitran, namle)
        listNhanVien.add(new NhanVienUyTin(1, "Nguyễn Văn Hùng", "Ca Sáng (06:00 - 12:00)", 98, 20,
                "Anh Hùng hỗ trợ rất nhiệt tình, sân sạch.", 5));
        listNhanVien.add(new NhanVienUyTin(2, "Trần Thị Mai", "Ca Chiều (12:00 - 17:00)", 72, 15,
                "Chị Mai vui vẻ, dễ thương.", 5));
        listNhanVien.add(new NhanVienUyTin(3, "Lê Hoàng Nam", "Ca Tối (17:00 - 22:00)", 42, 10,
                "Nhân viên làm thủ tục chậm, phải chờ 15 phút.", 2));

        // 5. Danh sách đánh giá mẫu gọn gàng để test Xếp hạng & Xử lý khiếu nại
        listReview.add(new ReviewItem(0, "Nguyễn Văn Hùng", "Nguyễn Minh Khang", 5,
                "Anh Hùng hỗ trợ rất nhiệt tình, sân sạch.",
                new String[]{"Phục vụ nhiệt tình", "Check-in nhanh"}));
        listReview.add(new ReviewItem(1, "Trần Thị Mai", "Trần Quốc Bảo", 5,
                "Chị Mai vui vẻ, dễ thương.",
                new String[]{"Giao nước nhanh"}));
        listReview.add(new ReviewItem(2, "Lê Hoàng Nam", "Lê Tuấn Kiệt", 2,
                "Nhân viên làm thủ tục chậm, phải chờ 15 phút.",
                new String[]{"Làm thủ tục lâu"}));

        // 6. Khởi tạo lịch phân ca nhân viên 7 ngày trong tuần
        initShiftSchedules();

        // 7. Khởi tạo dữ liệu doanh thu theo thời gian thực
        initFullMonthRevenue();

        // 8. Ca hiện tại bắt đầu gọn từ 0đ để nhân viên trực tiếp thao tác (Duyệt cọc / Thu tiền / Bán nước -> Kết ca)
        listHoaDonCaHienTai.clear();

        // 9. Đơn gọi nước mẫu của Sân 3 đang chơi
        listDonDichVu.clear();
        DonGoiDichVu sampleOrd = new DonGoiDichVu(
                "DV-101", 2, 3, "Sân 3", "17:15",
                "2× Nước suối Aquafina",
                "",
                20000, "DA_GIAO"
        );
        sampleOrd.itemQuantities.put(1, 2);
        listDonDichVu.add(sampleOrd);

        listThongBao.clear();
    }

    private static void initShiftSchedules() {
        listLichPhanCa.clear();
        listLichPhanCa.add(new ShiftDaySchedule("T2", "Thứ Hai", "Nguyễn Văn Hùng", "Trần Thị Mai", "Lê Hoàng Nam", ""));
        listLichPhanCa.add(new ShiftDaySchedule("T3", "Thứ Ba", "Nguyễn Văn Hùng", "Trần Thị Mai", "Lê Hoàng Nam", ""));
        listLichPhanCa.add(new ShiftDaySchedule("T4", "Thứ Tư", "Trần Thị Mai", "Nguyễn Văn Hùng", "Lê Hoàng Nam", ""));
        listLichPhanCa.add(new ShiftDaySchedule("T5", "Thứ Năm", "Nguyễn Văn Hùng", "Lê Hoàng Nam", "Trần Thị Mai", ""));
        listLichPhanCa.add(new ShiftDaySchedule("T6", "Thứ Sáu", "Nguyễn Văn Hùng", "Trần Thị Mai", "Lê Hoàng Nam", ""));
        listLichPhanCa.add(new ShiftDaySchedule("T7", "Thứ Bảy", "Trần Thị Mai", "Nguyễn Văn Hùng", "Lê Hoàng Nam", ""));
        listLichPhanCa.add(new ShiftDaySchedule("CN", "Chủ Nhật", "Nguyễn Văn Hùng", "Trần Thị Mai", "Lê Hoàng Nam", ""));
    }

    private static String getThuLabelForDate(int day, int month, int year) {
        Calendar c = Calendar.getInstance();
        c.set(year, month - 1, day, 0, 0, 0);
        int dow = c.get(Calendar.DAY_OF_WEEK);
        switch (dow) {
            case Calendar.MONDAY: return "T2";
            case Calendar.TUESDAY: return "T3";
            case Calendar.WEDNESDAY: return "T4";
            case Calendar.THURSDAY: return "T5";
            case Calendar.FRIDAY: return "T6";
            case Calendar.SATURDAY: return "T7";
            default: return "CN";
        }
    }

    private static void initFullMonthRevenue() {
        listDoanhThuThang.clear();

        int realDay = getRealTodayDay();
        int realMonth = getRealTodayMonth();
        int realYear = getRealTodayYear();
        Calendar cal = Calendar.getInstance();
        int maxDaysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        for (int day = 1; day <= maxDaysInMonth; day++) {
            String thu = getThuLabelForDate(day, realMonth, realYear);
            String dateStr = String.format(Locale.US, "%02d/%02d/%04d", day, realMonth, realYear);
            String codePrefix = String.format(Locale.US, "HD-%02d%02d-", day, realMonth);

            if (day == realDay) {
                // Ngày hôm nay theo thời gian thực: khớp 100% với 2 đơn đã thanh toán trong SQL Server
                DailyRevenueRecord todayRec = new DailyRevenueRecord(day, realMonth, realYear, thu,
                        doanhThuCocQR, doanhThuTaiQuay, doanhThuDichVu, 1);
                todayRec.danhSachHoaDon.add(new HoaDonChiTiet(codePrefix + "01", dateStr, "Sân 4", "08:00 - 10:00 (2 giờ)",
                        "Nguyễn Minh Khang", "0901234567", "Nguyễn Văn Hùng", "Ca Sáng",
                        48000, 112000, 15000, "1× Nước chanh muối Revive", "HOAN_THANH"));
                todayRec.danhSachHoaDon.add(new HoaDonChiTiet(codePrefix + "02", dateStr, "Sân 2", "19:00 - 21:00 (2 giờ)",
                        "Nguyễn Minh Khang", "0901234567", "Trần Thị Mai", "Ca Chiều",
                        48000, 0, 0, "Đã cọc 30% qua VietQR", "DA_COC"));
                listDoanhThuThang.add(todayRec);
            } else if (day < realDay && day >= realDay - 6) {
                // Các ngày gần đây trong tuần để biểu đồ 7 ngày có cột so sánh gọn gàng
                int coc = 96000;
                int quay = 224000;
                int dv = (day % 2 == 0) ? 45000 : 30000;
                DailyRevenueRecord rec = new DailyRevenueRecord(day, realMonth, realYear, thu, coc, quay, dv, 2);
                rec.danhSachHoaDon.add(new HoaDonChiTiet(codePrefix + "01", dateStr, "Sân 1", "08:00 - 10:00 (2 giờ)",
                        "Nguyễn Minh Khang", "0901234567", "Nguyễn Văn Hùng", "Ca Sáng",
                        48000, 112000, dv, "2× Nước suối Aquafina", "HOAN_THANH"));
                rec.danhSachHoaDon.add(new HoaDonChiTiet(codePrefix + "02", dateStr, "Sân 3", "18:00 - 20:00 (2 giờ)",
                        "Trần Quốc Bảo", "0987654321", "Trần Thị Mai", "Ca Chiều",
                        48000, 112000, 0, "Không gọi dịch vụ", "HOAN_THANH"));
                listDoanhThuThang.add(rec);
            } else {
                // Các ngày khác trong tháng để trống 0đ (không nhồi dữ liệu giả cũ)
                DailyRevenueRecord emptyRec = new DailyRevenueRecord(day, realMonth, realYear, thu, 0, 0, 0, 0);
                listDoanhThuThang.add(emptyRec);
            }
        }
    }

    public static DailyRevenueRecord getRevenueRecordForDate(int day, int month, int year) {
        initIfEmpty();
        int realDay = getRealTodayDay();
        int realMonth = getRealTodayMonth();
        int realYear = getRealTodayYear();

        if (realDay >= 1 && realDay <= listDoanhThuThang.size()) {
            DailyRevenueRecord todayRec = listDoanhThuThang.get(realDay - 1);
            todayRec.tienCocQR = doanhThuCocQR;
            todayRec.tienTaiQuay = doanhThuTaiQuay;
            todayRec.tienDichVu = doanhThuDichVu;
        }

        if (month == realMonth && year == realYear && day >= 1 && day <= listDoanhThuThang.size()) {
            return listDoanhThuThang.get(day - 1);
        }

        String key = String.format(Locale.US, "%02d/%02d/%04d", day, month, year);
        if (customDateMap.containsKey(key)) {
            return customDateMap.get(key);
        }

        String thu = getThuLabelForDate(day, month, year);
        DailyRevenueRecord custom = new DailyRevenueRecord(day, month, year, thu, 0, 0, 0, 0);
        customDateMap.put(key, custom);
        return custom;
    }

    public static DailyRevenueRecord getTodayRevenueRecord() {
        return getRevenueRecordForDate(getRealTodayDay(), getRealTodayMonth(), getRealTodayYear());
    }

    public static int nextId() {
        return nextBookingId++;
    }

    public static int getTongDoanhThu() {
        return doanhThuCocQR + doanhThuTaiQuay + doanhThuDichVu;
    }
}
