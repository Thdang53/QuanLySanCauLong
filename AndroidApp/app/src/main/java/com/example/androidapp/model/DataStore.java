package com.example.androidapp.model;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Kho dữ liệu dùng chung (Shared O2O State) đồng bộ 3 vai trò (Khách hàng, Nhân viên, Chủ sân)
 * và kết nối trực tiếp với SQL Server (BadmintonDB).
 */
public class DataStore {

    // Chế độ giao diện Sáng / Tối dùng chung
    public static boolean isDarkMode = false;

    // Cấu hình Tài khoản Ngân hàng nhận VietQR thật (Chủ sân có thể chỉnh trực tiếp trên App)
    public static String bankBin = "970436"; // Vietcombank
    public static String bankShortName = "Vietcombank";
    public static String bankAccountNo = "1029384756";
    public static String bankAccountName = "SAN CAU LONG DAVIES ARENA";

    public static final String[][] SUPPORTED_BANKS = {
            {"970436", "Vietcombank"},
            {"970422", "MB Bank"},
            {"970407", "Techcombank"},
            {"970415", "VietinBank"},
            {"970418", "BIDV"},
            {"970416", "ACB"}
    };

    // Danh sách dữ liệu cốt lõi
    public static final ArrayList<SanCauLong> listSan = new ArrayList<>();
    public static final ArrayList<LichDatSan> listLichDat = new ArrayList<>();
    public static final ArrayList<DichVuKho> listDichVu = new ArrayList<>();
    public static final ArrayList<NhanVienUyTin> listNhanVien = new ArrayList<>();
    public static final ArrayList<ReviewItem> listReview = new ArrayList<>();
    public static final ArrayList<ShiftDaySchedule> listLichPhanCa = new ArrayList<>();
    public static final ArrayList<DonGoiDichVu> listDonDichVu = new ArrayList<>();
    public static final ArrayList<YeuCauGiaHan> listGiaHan = new ArrayList<>();
    public static final ArrayList<DanhSachChoItem> listDanhSachCho = new ArrayList<>();
    public static final ArrayList<VoucherItem> listVouchers = new ArrayList<>();
    public static final ArrayList<HoaDonChiTiet> listTatCaHoaDon = new ArrayList<>();
    public static final ArrayList<RoleNotification> listRoleNotes = new ArrayList<>();
    public static final ArrayList<ChatMessage> listChatMessages = new ArrayList<>();
    public static final ArrayList<AuditLogItem> listAuditLogs = new ArrayList<>();
    public static final ArrayList<StockCheckRecord> listStockChecks = new ArrayList<>();
    public static final Set<String> shiftAttendanceKeys = new HashSet<>(); // "yyyy-MM-dd|slotIdx"

    // Hồ sơ Khách hàng & Điểm VIP (10 điểm / giờ chơi hoàn thành)
    public static String currentCustomerName = "Nguyễn Minh Khang";
    public static String currentCustomerPhone = "0901234567";
    public static String currentCustomerCode = "DA-0192";
    public static int customerVipPoints = 120; // Mặc định hạng Bạc (120đ -> giảm 5%)
    public static final Map<String, Integer> vipPointsByPhone = new HashMap<>();

    // Cấu hình giá theo khung giờ (Section 6.5)
    public static final DynamicPricingConfig pricingConfig = new DynamicPricingConfig();

    // Trạng thái doanh thu & ca trực hiện tại
    public static int doanhThuCocQR = 96000;
    public static int doanhThuTaiQuay = 240000;
    public static int doanhThuDichVu = 85000;
    public static boolean daKetCaHomNay = false;
    public static long startTimeSan3 = System.currentTimeMillis() - (25 * 60) * 1000L;

    private static int nextEntityId = 105;
    private static int nextInvoiceSeq = 10;

    // ==================== CÁC CLASS MÔ HÌNH NGHIỆP VỤ ====================

    public static class VipTier {
        public final String name;
        public final int minPoints;
        public final int discountPct;

        public VipTier(String name, int minPoints, int discountPct) {
            this.name = name;
            this.minPoints = minPoints;
            this.discountPct = discountPct;
        }
    }

    public static final VipTier[] VIP_TIERS = {
            new VipTier("Thành viên", 0, 0),
            new VipTier("Bạc", 50, 5),
            new VipTier("Vàng", 150, 10),
            new VipTier("Kim cương", 300, 15)
    };

    public static VipTier getVipTierForPoints(int pts) {
        VipTier cur = VIP_TIERS[0];
        for (VipTier t : VIP_TIERS) {
            if (pts >= t.minPoints) cur = t;
        }
        return cur;
    }

    public static VipTier getNextVipTier(int pts) {
        for (VipTier t : VIP_TIERS) {
            if (t.minPoints > pts) return t;
        }
        return null;
    }

    public static class DynamicPricingConfig {
        public boolean enabled = false;
        public int peakFrom = 17;
        public int peakTo = 21;
        public int peakPct = 25;
        public int offFrom = 9;
        public int offTo = 15;
        public int offPct = 15;
        public int weekendPct = 10;
    }

    public static class VoucherItem {
        public String code;
        public int pct;
        public String desc;
        public Integer fromHour; // null = cả ngày
        public Integer toHour;
        public boolean active;
        public int usedCount;

        public VoucherItem(String code, int pct, String desc, Integer fromHour, Integer toHour, boolean active) {
            this.code = code;
            this.pct = pct;
            this.desc = desc;
            this.fromHour = fromHour;
            this.toHour = toHour;
            this.active = active;
            this.usedCount = 0;
        }
    }

    public static class PriceQuote {
        public int hours;
        public int grossFee;
        public VipTier tier;
        public int vipDiscount;
        public VoucherItem appliedVoucher;
        public int voucherDiscount;
        public int recurringDiscount;
        public int finalFee;
        public int deposit30;
    }

    public static class PlanSession {
        public String dateIso;
        public PriceQuote quote;
        public boolean available;

        public PlanSession(String dateIso, PriceQuote quote, boolean available) {
            this.dateIso = dateIso;
            this.quote = quote;
            this.available = available;
        }
    }

    public static class DanhSachChoItem {
        public int id;
        public int courtId;
        public String dateIso;
        public int fromHour;
        public int toHour;
        public String customerPhone;
        public String status; // "WAIT" hoặc "FREE"

        public DanhSachChoItem(int id, int courtId, String dateIso, int fromHour, int toHour, String customerPhone) {
            this.id = id;
            this.courtId = courtId;
            this.dateIso = dateIso;
            this.fromHour = fromHour;
            this.toHour = toHour;
            this.customerPhone = customerPhone;
            this.status = "WAIT";
        }
    }

    public static class YeuCauGiaHan {
        public int id;
        public int bookingId;
        public int courtId;
        public int extraMinutes; // 30 hoặc 60
        public String status; // "WAIT", "OK", "NO"

        public YeuCauGiaHan(int id, int bookingId, int courtId, int extraMinutes) {
            this.id = id;
            this.bookingId = bookingId;
            this.courtId = courtId;
            this.extraMinutes = extraMinutes;
            this.status = "WAIT";
        }
    }

    public static class DonGoiDichVu {
        public int id;
        public String maDon;
        public int courtId;
        public String tenSan;
        public String thoiGianGoi;
        public String ghiChu;
        public int tongTien;
        public String payMethod; // "BILL" hoặc "QR"
        public String trangThai; // "WAIT" hoặc "DONE"
        public final Map<Integer, Integer> items = new LinkedHashMap<>();

        public DonGoiDichVu(int id, int courtId, String tenSan, Map<Integer, Integer> itemsMap,
                            int tongTien, String ghiChu, String payMethod, String trangThai) {
            this.id = id;
            this.maDon = "DV-" + id;
            this.courtId = courtId;
            this.tenSan = tenSan;
            this.thoiGianGoi = nowHHmm();
            if (itemsMap != null) this.items.putAll(itemsMap);
            this.tongTien = tongTien;
            this.ghiChu = ghiChu != null ? ghiChu : "";
            this.payMethod = payMethod != null ? payMethod : "BILL";
            this.trangThai = trangThai != null ? trangThai : "WAIT";
        }
    }

    public static class ReviewItem {
        public int staffIndex;
        public String staffName;
        public String customerName;
        public int stars;
        public String comment;
        public String[] chips;
        public boolean resolved = false;
        public String adminNote = "";
        public String adminReply = "";

        public ReviewItem(int staffIndex, String staffName, String customerName, int stars, String comment, String[] chips) {
            this.staffIndex = staffIndex;
            this.staffName = staffName;
            this.customerName = customerName;
            this.stars = stars;
            this.comment = comment;
            this.chips = chips != null ? chips : new String[0];
        }
    }

    public static class ShiftDaySchedule {
        public String thu;
        public String tenThuDayDu;
        public int[] staffIndices; // [caSangIdx, caChieuIdx, caToiIdx]
        public String ghiChuCa;

        public ShiftDaySchedule(String thu, String tenThuDayDu, int s0, int s1, int s2, String ghiChuCa) {
            this.thu = thu;
            this.tenThuDayDu = tenThuDayDu;
            this.staffIndices = new int[]{s0, s1, s2};
            this.ghiChuCa = ghiChuCa != null ? ghiChuCa : "";
        }
    }

    public static class HoaDonChiTiet {
        public String maHoaDon;
        public String ngayIso; // yyyy-MM-dd
        public int courtId;
        public String tenSan;
        public int gioTu;
        public int gioDen;
        public String tenKhach;
        public String sdtKhach;
        public boolean walkin;
        public int staffIdx;
        public String nhanVienThu;
        public int tienCocQR;
        public int tienThuTaiQuay;
        public int tienDichVu;
        public String chiTietDichVu;

        public HoaDonChiTiet(String maHoaDon, String ngayIso, int courtId, String tenSan,
                             int gioTu, int gioDen, String tenKhach, String sdtKhach,
                             boolean walkin, int staffIdx, String nhanVienThu,
                             int tienCocQR, int tienThuTaiQuay, int tienDichVu, String chiTietDichVu) {
            this.maHoaDon = maHoaDon;
            this.ngayIso = ngayIso;
            this.courtId = courtId;
            this.tenSan = tenSan;
            this.gioTu = gioTu;
            this.gioDen = gioDen;
            this.tenKhach = tenKhach;
            this.sdtKhach = sdtKhach != null ? sdtKhach : "";
            this.walkin = walkin;
            this.staffIdx = staffIdx;
            this.nhanVienThu = nhanVienThu;
            this.tienCocQR = tienCocQR;
            this.tienThuTaiQuay = tienThuTaiQuay;
            this.tienDichVu = tienDichVu;
            this.chiTietDichVu = chiTietDichVu != null ? chiTietDichVu : "";
        }

        public int getTongThu() {
            return tienCocQR + tienThuTaiQuay + tienDichVu;
        }
    }

    public static class RoleNotification {
        public int id;
        public String targetRole; // "CUSTOMER", "STAFF", "ADMIN"
        public String title;
        public String message;
        public String timeStr;
        public boolean read;

        public RoleNotification(int id, String targetRole, String title, String message, String timeStr, boolean read) {
            this.id = id;
            this.targetRole = targetRole;
            this.title = title;
            this.message = message;
            this.timeStr = timeStr;
            this.read = read;
        }
    }

    public static class ChatMessage {
        public String senderRole; // "CUSTOMER" hoặc "STAFF"
        public String senderName;
        public String content;
        public String timeStr;
        public boolean readByOther;

        public ChatMessage(String senderRole, String senderName, String content, String timeStr, boolean readByOther) {
            this.senderRole = senderRole;
            this.senderName = senderName;
            this.content = content;
            this.timeStr = timeStr;
            this.readByOther = readByOther;
        }
    }

    public static class AuditLogItem {
        public String timeStr;
        public String who;
        public String roleLabel;
        public String action;
        public String detail;

        public AuditLogItem(String timeStr, String who, String roleLabel, String action, String detail) {
            this.timeStr = timeStr;
            this.who = who;
            this.roleLabel = roleLabel;
            this.action = action;
            this.detail = detail;
        }
    }

    public static class StockCheckRecord {
        public String timeStr;
        public String staffName;
        public final ArrayList<String[]> deltas = new ArrayList<>();
    }

    public static final String[] DAYS_SHORT = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    public static final String[] DAYS_FULL = {"Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"};
    public static final String[][] SHIFT_SLOTS = {
            {"Ca Sáng", "06:00–12:00"},
            {"Ca Chiều", "12:00–17:00"},
            {"Ca Tối", "17:00–22:00"}
    };

    // ==================== KHỞI TẠO DỮ LIỆU MẪU CHUẨN ====================

    public static synchronized void initIfEmpty() {
        if (!listSan.isEmpty()) return;

        String today = getRealTodayIso();
        vipPointsByPhone.put("0901234567", 120);
        vipPointsByPhone.put("0912345678", 60);
        vipPointsByPhone.put("0987654321", 160);

        // 1. 6 sân chuẩn (Trống, Đã đặt cọc, Đang chơi, Bảo trì)
        listSan.add(new SanCauLong(1, "Sân 1", "Ánh sáng chuẩn thi đấu quốc tế", 80000, 4.9, "TRONG"));
        listSan.add(new SanCauLong(2, "Sân 2", "Gần quầy nước, thoáng mát", 80000, 4.8, "DA_DAT"));
        listSan.add(new SanCauLong(3, "Sân 3", "Thảm mới chống trượt cao cấp", 80000, 5.0, "DANG_CHOI"));
        listSan.add(new SanCauLong(4, "Sân 4", "Khu vực yên tĩnh, trần cao", 80000, 4.7, "TRONG"));
        listSan.add(new SanCauLong(5, "Sân 5", "Hệ thống đèn LED chống chói", 80000, 4.8, "TRONG"));
        listSan.add(new SanCauLong(6, "Sân 6", "Đang bảo trì thay lưới & thảm", 80000, 4.6, "BAO_TRI"));

        // 2. Kho dịch vụ (kèm danh mục drink / gear & số lượng đã bán)
        listDichVu.add(new DichVuKho(1, "Nước suối Aquafina", 10000, "Chai", 50, "💧", "drink", 34));
        listDichVu.add(new DichVuKho(2, "Nước chanh muối Revive", 15000, "Chai", 40, "🍋", "drink", 21));
        listDichVu.add(new DichVuKho(3, "Quả cầu lông Hải Yến", 20000, "Quả", 100, "🏸", "gear", 15));
        listDichVu.add(new DichVuKho(4, "Thuê vợt Yonex", 30000, "Cây", 15, "🎾", "gear", 9));

        // 3. 3 Nhân viên
        listNhanVien.add(new NhanVienUyTin(1, "Nguyễn Văn Hùng", "Ca Sáng (06:00–12:00)", 98, 20,
                "Anh Hùng hỗ trợ rất nhiệt tình, sân sạch.", 5));
        listNhanVien.add(new NhanVienUyTin(2, "Trần Thị Mai", "Ca Chiều (12:00–17:00)", 72, 15,
                "Chị Mai vui vẻ, dễ thương.", 5));
        listNhanVien.add(new NhanVienUyTin(3, "Lê Hoàng Nam", "Ca Tối (17:00–22:00)", 42, 10,
                "Nhân viên làm thủ tục chậm, phải chờ 15 phút.", 2));

        // 4. Lịch đặt mẫu hôm nay khớp với Davies Arena (1).html
        LichDatSan b1 = new LichDatSan(1, 2, "Sân 2", "Nguyễn Minh Khang", "0901234567",
                today, 19, 21, 160000, 48000, "DA_COC", "Nguyễn Văn Hùng");
        listLichDat.add(b1);

        LichDatSan b2 = new LichDatSan(2, 3, "Sân 3", "Nguyễn Minh Khang", "0901234567",
                today, 17, 19, 160000, 48000, "DANG_CHOI", "Nguyễn Văn Hùng");
        b2.setStartTimeMillis(startTimeSan3);
        b2.addServiceItem(listDichVu.get(0), 2, true); // 2× Aquafina
        listLichDat.add(b2);

        LichDatSan b3 = new LichDatSan(3, 4, "Sân 4", "Nguyễn Minh Khang", "0901234567",
                today, 8, 10, 160000, 48000, "HOAN_THANH", "Nguyễn Văn Hùng");
        b3.addServiceItem(listDichVu.get(1), 1, true); // 1× Revive
        listLichDat.add(b3);

        LichDatSan b4 = new LichDatSan(4, 1, "Sân 1", "Lê Tuấn Kiệt", "0912345678",
                today, 20, 22, 160000, 48000, "CHO_DUYET", "Nguyễn Văn Hùng");
        listLichDat.add(b4);

        // 5. Đánh giá khách hàng mẫu
        listReview.add(new ReviewItem(0, "Nguyễn Văn Hùng", "Minh Anh", 5,
                "Anh Hùng hỗ trợ rất nhiệt tình, sân sạch.",
                new String[]{"Phục vụ nhiệt tình", "Check-in nhanh"}));
        listReview.add(new ReviewItem(1, "Trần Thị Mai", "Quốc Bảo", 5,
                "Chị Mai vui vẻ, dễ thương.",
                new String[]{"Thái độ thân thiện"}));
        listReview.add(new ReviewItem(2, "Lê Hoàng Nam", "Thu Hà", 2,
                "Nhân viên làm thủ tục chậm, phải chờ 15 phút.",
                new String[]{}));
        listReview.add(new ReviewItem(0, "Nguyễn Văn Hùng", "Đức Thịnh", 4,
                "Mọi thứ ổn, sẽ quay lại.",
                new String[]{"Sân sạch đẹp"}));

        // 6. Lịch phân ca 7 ngày trong tuần (T2..CN)
        for (int d = 0; d < 7; d++) {
            listLichPhanCa.add(new ShiftDaySchedule(
                    DAYS_SHORT[d], DAYS_FULL[d], d % 3, (d + 1) % 3, (d + 2) % 3, ""));
        }

        // 7. Đơn gọi nước đang chờ giao mẫu (giống orders trong HTML)
        Map<Integer, Integer> sampleDrinkMap = new LinkedHashMap<>();
        sampleDrinkMap.put(3, 2); // 2× Quả cầu lông Hải Yến
        listDonDichVu.add(new DonGoiDichVu(90, 3, "Sân 3", sampleDrinkMap, 40000, "Giao gấp", "BILL", "WAIT"));

        // 8. Mã khuyến mãi (DAVIES10, TRUA20, CHAOBAN)
        listVouchers.add(new VoucherItem("DAVIES10", 10, "Giảm 10% tiền sân", null, null, true));
        listVouchers.add(new VoucherItem("TRUA20", 20, "Giảm 20% giờ trưa 11–14h", 11, 14, true));
        listVouchers.add(new VoucherItem("CHAOBAN", 15, "Giảm 15% cho khách mới", null, null, false));

        // 9. Hóa đơn 7 ngày gần nhất (bao gồm cả đơn thường và khách vãng lai để test báo cáo & bộ lọc)
        seedSampleInvoices(today);

        // 10. Thông báo mẫu & Tin nhắn chat khởi đầu & Nhật ký
        listRoleNotes.add(new RoleNotification(nextId(), "CUSTOMER",
                "Chào mừng bạn đến Davies Arena",
                "Hạng Bạc giảm 5% tiền sân. Nhập mã DAVIES10 để giảm thêm 10%.",
                "08:00", false));
        listChatMessages.add(new ChatMessage("STAFF", "Quầy lễ tân Davies Arena",
                "Xin chào! Bạn cần hỗ trợ đổi giờ đặt, hỏi giá sân hay kiểm tra đồ bỏ quên cứ nhắn tại đây nhé.",
                "08:05", true));
        listAuditLogs.add(new AuditLogItem(nowFullStr(), "Chủ sân / Quản lý", "Chủ sân",
                "Khởi tạo hệ thống", "Tạo 6 sân chuẩn, giá gốc 80.000đ/giờ"));
    }

    private static void seedSampleInvoices(String todayIso) {
        String[] custNames = {"Nguyễn Minh Khang", "Lê Thu Hà", "Phạm Đức Thịnh", "Vũ Minh Anh", "Đỗ Gia Huy"};
        String[] walkinNames = {"Anh Tuấn", "Chị Lan", "Bạn Hải"};
        int seq = 1;

        // 2 hóa đơn hôm nay
        listTatCaHoaDon.add(new HoaDonChiTiet(
                String.format(Locale.US, "HD%04d", seq++), todayIso, 4, "Sân 4", 8, 10,
                "Nguyễn Minh Khang", "0901234567", false, 0, "Nguyễn Văn Hùng",
                48000, 112000, 15000, "1× Nước chanh muối Revive"));
        listTatCaHoaDon.add(new HoaDonChiTiet(
                String.format(Locale.US, "HD%04d", seq++), todayIso, 1, "Sân 1", 17, 19,
                "Lê Thu Hà", "0912345678", false, 1, "Trần Thị Mai",
                48000, 128000, 70000, "2× Nước suối, 1× Cầu Hải Yến, 1× Thuê vợt"));

        // Các ngày trước đó trong 7 ngày để biểu đồ cột & bản đồ nhiệt phong phú
        for (int back = 1; back <= 6; back++) {
            String dIso = addDaysIso(todayIso, -back);
            int count = 3 + (back % 2);
            for (int k = 0; k < count; k++) {
                int h = 2;
                int from = 7 + k * 3;
                int fee = h * 80000;
                boolean isWalk = ((seq % 4) == 0);
                int coc = isWalk ? 0 : Math.round(fee * 0.3f);
                int counter = fee - coc;
                int svc = new int[]{0, 15000, 30000, 45000}[(back + k) % 4];
                int cId = 1 + ((back + k) % 5);
                int stf = (back + k) % 3;
                String cName = isWalk ? walkinNames[seq % walkinNames.length] : custNames[(back + k) % custNames.length];
                String cPhone = isWalk ? ("0912000" + (100 + seq)) : "0987654321";

                listTatCaHoaDon.add(new HoaDonChiTiet(
                        String.format(Locale.US, "HD%04d", seq++), dIso, cId, "Sân " + cId,
                        from, from + h, cName, cPhone, isWalk, stf, listNhanVien.get(stf).getHoTen(),
                        coc, counter, svc, svc > 0 ? "Nước uống & cầu lông" : "Không gọi dịch vụ"));
            }
        }
        nextInvoiceSeq = seq;
    }

    // ==================== CÔNG THỨC TÍNH GIÁ, TRÙNG GIỜ & HẠNG VIP ====================

    public static int nextId() {
        return nextEntityId++;
    }

    public static String nextInvoiceCode() {
        return String.format(Locale.US, "HD%04d", nextInvoiceSeq++);
    }

    public static SanCauLong findCourtById(int id) {
        for (SanCauLong c : listSan) {
            if (c.getId() == id) return c;
        }
        return listSan.isEmpty() ? null : listSan.get(0);
    }

    public static DichVuKho findServiceById(int id) {
        for (DichVuKho d : listDichVu) {
            if (d.getId() == id) return d;
        }
        return null;
    }

    public static LichDatSan findBookingById(int id) {
        for (LichDatSan b : listLichDat) {
            if (b.getId() == id) return b;
        }
        return null;
    }

    public static int getHourPrice(SanCauLong court, String dateIso, int hour) {
        if (court == null) return 80000;
        double p = court.getGiaMoiGio();
        if (pricingConfig.enabled) {
            double pctDelta = 0;
            if (hour >= pricingConfig.peakFrom && hour < pricingConfig.peakTo) {
                pctDelta += pricingConfig.peakPct;
            }
            if (hour >= pricingConfig.offFrom && hour < pricingConfig.offTo) {
                pctDelta -= pricingConfig.offPct;
            }
            if (getMondayDayIndex(dateIso) >= 5) { // T7, CN
                pctDelta += pricingConfig.weekendPct;
            }
            p = p * (1.0 + pctDelta / 100.0);
        }
        return (int) (Math.round(p / 1000.0) * 1000L);
    }

    public static boolean isHourBusy(int courtId, String dateIso, int hour, int ignoreBookingId) {
        for (LichDatSan b : listLichDat) {
            if (b.getId() == ignoreBookingId) continue;
            if (b.getMaSan() != courtId) continue;
            if (!dateIso.equals(b.getNgayIso())) continue;
            String st = b.getTrangThai();
            if ("DA_HUY".equals(st) || "MAT_COC".equals(st)) continue;
            if (hour >= b.getGioTu() && hour < b.getEndHourOccupied()) {
                return true;
            }
        }
        return false;
    }

    public static PriceQuote calculateQuote(int courtId, String dateIso, int fromHour, int toHour,
                                            String voucherCode, boolean recurring) {
        SanCauLong court = findCourtById(courtId);
        PriceQuote q = new PriceQuote();
        q.hours = Math.max(0, toHour - fromHour);
        int gross = 0;
        for (int h = fromHour; h < toHour; h++) {
            gross += getHourPrice(court, dateIso, h);
        }
        q.grossFee = gross;
        q.tier = getVipTierForPoints(customerVipPoints);
        q.vipDiscount = Math.round(gross * q.tier.discountPct / 100f);
        q.recurringDiscount = recurring ? Math.round(gross * 0.10f) : 0;

        if (voucherCode != null && !voucherCode.trim().isEmpty()) {
            String clean = voucherCode.trim().toUpperCase(Locale.US);
            for (VoucherItem v : listVouchers) {
                if (v.active && v.code.equalsIgnoreCase(clean)) {
                    boolean timeValid = (v.fromHour == null || v.toHour == null)
                            || (fromHour >= v.fromHour && toHour <= v.toHour);
                    if (timeValid) {
                        q.appliedVoucher = v;
                        q.voucherDiscount = Math.round(gross * v.pct / 100f);
                    }
                    break;
                }
            }
        }

        q.finalFee = Math.max(0, gross - q.vipDiscount - q.voucherDiscount - q.recurringDiscount);
        q.deposit30 = Math.round(q.finalFee * 0.30f);
        return q;
    }

    public static ArrayList<PlanSession> buildPlanSessions(int courtId, String startDateIso,
                                                           int fromHour, int toHour,
                                                           String voucherCode, boolean recurring, int weeks) {
        int count = recurring ? Math.max(2, weeks) : 1;
        ArrayList<PlanSession> list = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            String dIso = addDaysIso(startDateIso, 7 * k);
            boolean conflict = (toHour <= fromHour);
            for (int h = fromHour; h < toHour; h++) {
                if (isHourBusy(courtId, dIso, h, -1)) {
                    conflict = true;
                    break;
                }
            }
            PriceQuote quote = calculateQuote(courtId, dIso, fromHour, toHour, voucherCode, recurring);
            list.add(new PlanSession(dIso, quote, !conflict));
        }
        return list;
    }

    /**
     * Quyền riêng tư đơn đặt sân cho Khách hàng (Section 12.4):
     * Khách vãng lai chỉ hiển thị trong lịch của khách nếu SĐT trùng với SĐT tài khoản đang đăng nhập.
     */
    public static boolean belongsToCurrentCustomer(LichDatSan b) {
        if (!b.isLaKhachVangLai()) {
            return b.getSoDienThoai() == null
                    || b.getSoDienThoai().equals(currentCustomerPhone)
                    || b.getTenKhach().equalsIgnoreCase(currentCustomerName);
        }
        return b.getSoDienThoai() != null && b.getSoDienThoai().equals(currentCustomerPhone);
    }

    public static int getNowPlayableHour() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return Math.min(21, Math.max(6, h));
    }

    public static int getMaxConsecutiveWalkInHours(int courtId) {
        String today = getRealTodayIso();
        int h0 = getNowPlayableHour();
        int k = 0;
        while (k < 4 && (h0 + k) < 22 && !isHourBusy(courtId, today, h0 + k, -1)) {
            k++;
        }
        return k;
    }

    // ==================== TIỆN ÍCH THÔNG BÁO, NHẬT KÝ & NGÀY THÁNG ====================

    public static int countUnreadNotes(String role) {
        int c = 0;
        for (RoleNotification n : listRoleNotes) {
            if (role.equalsIgnoreCase(n.targetRole) && !n.read) c++;
        }
        return c;
    }

    public static int countUnreadChatFor(String receiverRole) {
        int c = 0;
        for (ChatMessage m : listChatMessages) {
            if (!m.senderRole.equalsIgnoreCase(receiverRole) && !m.readByOther) c++;
        }
        return c;
    }

    public static void pushNotification(String targetRole, String title, String message) {
        listRoleNotes.add(0, new RoleNotification(nextId(), targetRole, title, message, nowHHmm(), false));
    }

    public static void addAuditLog(SqlServerHelper sql, String who, String roleLabel, String action, String detail) {
        String ts = nowFullStr();
        listAuditLogs.add(0, new AuditLogItem(ts, who, roleLabel, action, detail));
        if (sql != null) {
            sql.logAuditAsync(ts, who, roleLabel, action, detail);
        }
    }

    public static void checkLowStockAndNotifyAdmin() {
        for (DichVuKho x : listDichVu) {
            if (x.getSoLuongTon() < 20 && !x.isDaCanhBaoSapHet()) {
                x.setDaCanhBaoSapHet(true);
                pushNotification("ADMIN", "Sắp hết hàng trong kho",
                        x.getTenMon() + " chỉ còn tồn " + x.getSoLuongTon() + " " + x.getDonVi());
            }
        }
    }

    public static void checkWaitlistOnCancel(int courtId, String dateIso) {
        for (DanhSachChoItem w : listDanhSachCho) {
            if ("WAIT".equals(w.status) && w.courtId == courtId && dateIso.equals(w.dateIso)) {
                boolean allFree = true;
                for (int h = w.fromHour; h < w.toHour; h++) {
                    if (isHourBusy(w.courtId, w.dateIso, h, -1)) {
                        allFree = false;
                        break;
                    }
                }
                if (allFree) {
                    w.status = "FREE";
                    pushNotification("CUSTOMER", "Sân đã có chỗ trống!",
                            String.format(Locale.US, "Sân %d • %02d:00-%02d:00 ngày %s đã trống. Đặt ngay!",
                                    w.courtId, w.fromHour, w.toHour, formatIsoToVN(w.dateIso)));
                }
            }
        }
    }

    public static String getRealTodayIso() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    public static String addDaysIso(String dateIso, int deltaDays) {
        try {
            String[] p = dateIso.split("-");
            Calendar c = Calendar.getInstance();
            c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 12, 0, 0);
            c.add(Calendar.DAY_OF_MONTH, deltaDays);
            return String.format(Locale.US, "%04d-%02d-%02d",
                    c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        } catch (Exception e) {
            return getRealTodayIso();
        }
    }

    public static int getMondayDayIndex(String dateIso) {
        try {
            String[] p = dateIso.split("-");
            Calendar c = Calendar.getInstance();
            c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 12, 0, 0);
            int dow = c.get(Calendar.DAY_OF_WEEK); // SUNDAY=1, MONDAY=2..SATURDAY=7
            return (dow == Calendar.SUNDAY) ? 6 : (dow - Calendar.MONDAY);
        } catch (Exception e) {
            return 0;
        }
    }

    public static String formatIsoToVN(String dateIso) {
        if (dateIso == null || !dateIso.contains("-")) return dateIso != null ? dateIso : "";
        String[] p = dateIso.split("-");
        if (p.length < 3) return dateIso;
        return p[2] + "/" + p[1] + "/" + p[0];
    }

    public static String nowHHmm() {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
    }

    public static synchronized void applyServerSyncLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        initIfEmpty();

        ArrayList<SanCauLong> sqlCourts = new ArrayList<>();
        ArrayList<DichVuKho> sqlServices = new ArrayList<>();
        ArrayList<LichDatSan> sqlBookings = new ArrayList<>();
        ArrayList<HoaDonChiTiet> sqlInvoices = new ArrayList<>();
        ArrayList<VoucherItem> sqlVouchers = new ArrayList<>();
        ArrayList<AuditLogItem> sqlAudits = new ArrayList<>();
        Set<String> sqlInvCodes = new HashSet<>();

        int maxBookingId = nextEntityId;
        int maxInvSeq = nextInvoiceSeq;

        for (String line : lines) {
            if (line == null || line.isEmpty() || "OK|SYNC".equals(line)) continue;
            String[] p = line.split("\\|", -1);
            String tag = p[0];
            try {
                if ("COURT".equals(tag) && p.length >= 6) {
                    int id = Integer.parseInt(p[1].trim());
                    SanCauLong old = findCourtById(id);
                    double rating = (old != null && old.getId() == id) ? old.getDiemSao() : 4.8;
                    sqlCourts.add(new SanCauLong(id, p[2].trim(), p[3].trim(),
                            Integer.parseInt(p[4].trim()), rating, p[5].trim()));
                } else if ("SERVICE".equals(tag) && p.length >= 7) {
                    int id = Integer.parseInt(p[1].trim());
                    DichVuKho old = findServiceById(id);
                    String emoji = old != null ? old.getBieuTuong() : ("drink".equalsIgnoreCase(p[6].trim()) ? "🥤" : "🏸");
                    int sold = old != null ? old.getSoLuongDaBan() : 0;
                    sqlServices.add(new DichVuKho(id, p[2].trim(), Integer.parseInt(p[3].trim()),
                            p[4].trim(), Integer.parseInt(p[5].trim()), emoji, p[6].trim(), sold));
                } else if ("BOOKING".equals(tag) && p.length >= 16) {
                    int id = Integer.parseInt(p[1].trim());
                    int courtId = Integer.parseInt(p[2].trim());
                    String tenSan = p[3].trim();
                    String tenKhach = p[4].trim();
                    String sdt = p[5].trim();
                    String ngayIso = p[6].trim();
                    int gioTu = Integer.parseInt(p[7].trim());
                    int gioDen = Integer.parseInt(p[8].trim());
                    int tienSan = Integer.parseInt(p[9].trim());
                    int tienCoc = Integer.parseInt(p[10].trim());
                    String trangThai = p[11].trim();
                    String maChuoi = p[12].trim();
                    int phutGiaHan = Integer.parseInt(p[13].trim());
                    boolean walkin = "1".equals(p[14].trim());
                    int tienTraTruoc = Integer.parseInt(p[15].trim());

                    LichDatSan b = new LichDatSan(id, courtId, tenSan, tenKhach, sdt,
                            ngayIso, gioTu, gioDen, tienSan, tienCoc, trangThai, "Nguyễn Văn Hùng");
                    if (!maChuoi.isEmpty()) b.setMaChuoiCoDinh(maChuoi);
                    b.setPhutGiaHan(phutGiaHan);
                    b.setLaKhachVangLai(walkin);
                    b.setTienTraTruoc(tienTraTruoc);
                    if ("DANG_CHOI".equals(trangThai)) {
                        b.setStartTimeMillis(startTimeSan3);
                    }
                    sqlBookings.add(b);
                    if (id >= maxBookingId) maxBookingId = id + 1;
                } else if ("INVOICE".equals(tag) && p.length >= 12) {
                    String code = p[1].trim();
                    String ngayIso = p[2].trim();
                    String tenSan = p[3].trim();
                    int tienDichVu = Integer.parseInt(p[5].trim());
                    int tienCoc = Integer.parseInt(p[6].trim());
                    int tienQuay = Integer.parseInt(p[7].trim());
                    boolean walkin = "1".equals(p[8].trim());
                    String tenKhach = p[9].trim();
                    String sdt = p[10].trim();
                    String nvThu = p[11].trim();

                    int courtId = 1;
                    String digits = tenSan.replaceAll("\\D+", "");
                    if (!digits.isEmpty()) courtId = Integer.parseInt(digits);
                    int stfIdx = 0;
                    for (int i = 0; i < listNhanVien.size(); i++) {
                        if (listNhanVien.get(i).getHoTen().equalsIgnoreCase(nvThu)) {
                            stfIdx = i;
                            break;
                        }
                    }
                    sqlInvoices.add(new HoaDonChiTiet(code, ngayIso, courtId, tenSan, 18, 20,
                            tenKhach, sdt, walkin, stfIdx, nvThu, tienCoc, tienQuay, tienDichVu,
                            tienDichVu > 0 ? "Dịch vụ tại sân" : "Không gọi dịch vụ"));
                    sqlInvCodes.add(code);

                    String seqDigits = code.replaceAll("\\D+", "");
                    if (!seqDigits.isEmpty()) {
                        int seqVal = Integer.parseInt(seqDigits);
                        if (seqVal >= maxInvSeq) maxInvSeq = seqVal + 1;
                    }
                } else if ("VIP".equals(tag) && p.length >= 3) {
                    String phone = p[1].trim();
                    int pts = Integer.parseInt(p[2].trim());
                    vipPointsByPhone.put(phone, pts);
                    if (phone.equals(currentCustomerPhone)) {
                        customerVipPoints = pts;
                    }
                } else if ("VOUCHER".equals(tag) && p.length >= 8) {
                    Integer fh = p[4].trim().isEmpty() ? null : Integer.parseInt(p[4].trim());
                    Integer th = p[5].trim().isEmpty() ? null : Integer.parseInt(p[5].trim());
                    VoucherItem v = new VoucherItem(p[1].trim(), Integer.parseInt(p[2].trim()),
                            p[3].trim(), fh, th, "1".equals(p[6].trim()));
                    v.usedCount = Integer.parseInt(p[7].trim());
                    sqlVouchers.add(v);
                } else if ("AUDIT".equals(tag) && p.length >= 6) {
                    sqlAudits.add(new AuditLogItem(p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim(), p[5].trim()));
                }
            } catch (Exception ignored) {
            }
        }

        if (!sqlCourts.isEmpty()) {
            listSan.clear();
            listSan.addAll(sqlCourts);
        }
        if (!sqlServices.isEmpty()) {
            listDichVu.clear();
            listDichVu.addAll(sqlServices);
        }
        if (!sqlBookings.isEmpty()) {
            listLichDat.clear();
            listLichDat.addAll(sqlBookings);
        }
        if (!sqlInvoices.isEmpty()) {
            ArrayList<HoaDonChiTiet> merged = new ArrayList<>(sqlInvoices);
            for (HoaDonChiTiet old : listTatCaHoaDon) {
                if (!sqlInvCodes.contains(old.maHoaDon)) {
                    merged.add(old);
                }
            }
            listTatCaHoaDon.clear();
            listTatCaHoaDon.addAll(merged);
        }
        if (!sqlVouchers.isEmpty()) {
            listVouchers.clear();
            listVouchers.addAll(sqlVouchers);
        }
        if (!sqlAudits.isEmpty()) {
            listAuditLogs.clear();
            listAuditLogs.addAll(sqlAudits);
        }

        nextEntityId = maxBookingId;
        nextInvoiceSeq = maxInvSeq;

        // Cập nhật doanh thu hôm nay theo dữ liệu thật
        String today = getRealTodayIso();
        int sumCoc = 0, sumQuay = 0, sumSvc = 0;
        for (HoaDonChiTiet hd : listTatCaHoaDon) {
            if (today.equals(hd.ngayIso)) {
                sumCoc += hd.tienCocQR;
                sumQuay += hd.tienThuTaiQuay;
                sumSvc += hd.tienDichVu;
            }
        }
        if (sumCoc + sumQuay + sumSvc > 0) {
            doanhThuCocQR = sumCoc;
            doanhThuTaiQuay = sumQuay;
            doanhThuDichVu = sumSvc;
        }
    }

    public static String nowFullStr() {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());
    }
}
