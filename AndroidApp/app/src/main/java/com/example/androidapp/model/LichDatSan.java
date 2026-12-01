package com.example.androidapp.model;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class LichDatSan {
    private int id;
    private int maSan;
    private String tenSan;
    private String tenKhach;
    private String soDienThoai;
    private String ngayIso;     // yyyy-MM-dd
    private int gioTu;          // 6..21
    private int gioDen;         // 7..22
    private int soGio;
    private String gioMoc;      // VD: "18:00"
    private String khungGio;    // VD: "2026-11-26 • 18:00 - 20:00 (2 giờ)"
    private int tienSan;
    private int tienCoc30;
    private int tienDichVu;
    private String trangThai;   // CHO_DUYET, DA_COC, DANG_CHOI, HOAN_THANH, DA_HUY, MAT_COC
    private String nhanVienThu;
    private boolean daDanhGia;
    private String chiTietDichVu = "";
    private int tienDichVuDaTraQR = 0;
    private long startTimeMillis = 0L;
    private int soSaoDanhGia = 0;
    private String nhanXetDanhGia = "";

    // Mở rộng cho Chuỗi cố định hàng tuần, Gia hạn giờ chơi & Khách vãng lai (Section 4, 5, 12)
    private String maChuoiCoDinh = null;
    private int phutGiaHan = 0;
    private boolean laKhachVangLai = false;
    private int tienTraTruoc = 0;
    private boolean remindedBeforePlay = false;
    private boolean warnedEndingSoon = false;
    public final Map<Integer, Integer> serviceQtyMap = new LinkedHashMap<>();

    public LichDatSan(int id, int maSan, String tenSan, String tenKhach, String soDienThoai,
                      String gioMoc, String khungGio, int tienSan, int tienCoc30,
                      int tienDichVu, String trangThai, String nhanVienThu, boolean daDanhGia) {
        this.id = id;
        this.maSan = maSan;
        this.tenSan = tenSan;
        this.tenKhach = tenKhach;
        this.soDienThoai = soDienThoai;
        this.gioMoc = gioMoc;
        this.khungGio = khungGio;
        this.tienSan = tienSan;
        this.tienCoc30 = tienCoc30;
        this.tienDichVu = tienDichVu;
        this.trangThai = trangThai;
        this.nhanVienThu = nhanVienThu;
        this.daDanhGia = daDanhGia;
        this.ngayIso = DataStore.getRealTodayIso();
        parseHoursFromKhungGio(gioMoc, khungGio);
    }

    public LichDatSan(int id, int maSan, String tenSan, String tenKhach, String soDienThoai,
                      String ngayIso, int gioTu, int gioDen, int tienSan, int tienCoc30,
                      String trangThai, String nhanVienThu) {
        this.id = id;
        this.maSan = maSan;
        this.tenSan = tenSan;
        this.tenKhach = tenKhach;
        this.soDienThoai = soDienThoai;
        this.ngayIso = ngayIso;
        this.gioTu = gioTu;
        this.gioDen = gioDen;
        this.soGio = Math.max(1, gioDen - gioTu);
        this.gioMoc = String.format(Locale.US, "%02d:00", gioTu);
        this.khungGio = String.format(Locale.US, "%s • %02d:00 - %02d:00 (%d giờ)",
                ngayIso, gioTu, gioDen, soGio);
        this.tienSan = tienSan;
        this.tienCoc30 = tienCoc30;
        this.tienDichVu = 0;
        this.trangThai = trangThai;
        this.nhanVienThu = nhanVienThu;
        this.daDanhGia = false;
    }

    private void parseHoursFromKhungGio(String moc, String kg) {
        try {
            int f = Integer.parseInt(moc.substring(0, 2));
            this.gioTu = f;
            this.gioDen = Math.min(22, f + 2);
            this.soGio = Math.max(1, gioDen - gioTu);
        } catch (Exception e) {
            this.gioTu = 18;
            this.gioDen = 20;
            this.soGio = 2;
        }
    }

    public int getEndHourOccupied() {
        return gioDen + (phutGiaHan > 0 ? (int) Math.ceil(phutGiaHan / 60.0) : 0);
    }

    public String getDisplayDateAndTime() {
        String base = String.format(Locale.US, "%s • %02d:00 - %02d:00 (%d giờ)",
                ngayIso, gioTu, gioDen, soGio);
        if (phutGiaHan > 0) {
            base += " +" + phutGiaHan + "p";
        }
        return base;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getMaSan() { return maSan; }
    public String getTenSan() { return tenSan; }
    public String getTenKhach() { return tenKhach; }
    public void setTenKhach(String tenKhach) { this.tenKhach = tenKhach; }
    public String getSoDienThoai() { return soDienThoai; }
    public void setSoDienThoai(String soDienThoai) { this.soDienThoai = soDienThoai; }
    public String getNgayIso() { return ngayIso; }
    public void setNgayIso(String ngayIso) { this.ngayIso = ngayIso; }
    public int getGioTu() { return gioTu; }
    public int getGioDen() { return gioDen; }
    public int getSoGio() { return soGio; }
    public String getGioMoc() { return gioMoc; }
    public String getKhungGio() { return getDisplayDateAndTime(); }
    public int getTienSan() { return tienSan; }
    public void setTienSan(int tienSan) { this.tienSan = tienSan; }
    public int getTienCoc30() { return tienCoc30; }
    public void setTienCoc30(int tienCoc30) { this.tienCoc30 = tienCoc30; }
    public int getTienDichVu() { return tienDichVu; }
    public void setTienDichVu(int tienDichVu) { this.tienDichVu = tienDichVu; }
    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    public String getNhanVienThu() { return nhanVienThu; }
    public void setNhanVienThu(String nhanVienThu) { this.nhanVienThu = nhanVienThu; }
    public boolean isDaDanhGia() { return daDanhGia; }
    public void setDaDanhGia(boolean daDanhGia) { this.daDanhGia = daDanhGia; }
    public String getChiTietDichVu() { return chiTietDichVu; }
    public void setChiTietDichVu(String chiTietDichVu) { this.chiTietDichVu = chiTietDichVu; }
    public int getTienDichVuDaTraQR() { return tienDichVuDaTraQR; }
    public void setTienDichVuDaTraQR(int tienDichVuDaTraQR) { this.tienDichVuDaTraQR = tienDichVuDaTraQR; }
    public long getStartTimeMillis() { return startTimeMillis; }
    public void setStartTimeMillis(long startTimeMillis) { this.startTimeMillis = startTimeMillis; }
    public int getSoSaoDanhGia() { return soSaoDanhGia; }
    public void setSoSaoDanhGia(int soSaoDanhGia) { this.soSaoDanhGia = soSaoDanhGia; }
    public String getNhanXetDanhGia() { return nhanXetDanhGia; }
    public void setNhanXetDanhGia(String nhanXetDanhGia) { this.nhanXetDanhGia = nhanXetDanhGia; }
    public String getMaChuoiCoDinh() { return maChuoiCoDinh; }
    public void setMaChuoiCoDinh(String maChuoiCoDinh) { this.maChuoiCoDinh = maChuoiCoDinh; }
    public int getPhutGiaHan() { return phutGiaHan; }
    public void setPhutGiaHan(int phutGiaHan) { this.phutGiaHan = phutGiaHan; }
    public boolean isLaKhachVangLai() { return laKhachVangLai; }
    public void setLaKhachVangLai(boolean laKhachVangLai) { this.laKhachVangLai = laKhachVangLai; }
    public int getTienTraTruoc() { return tienTraTruoc; }
    public void setTienTraTruoc(int tienTraTruoc) { this.tienTraTruoc = tienTraTruoc; }
    public boolean isRemindedBeforePlay() { return remindedBeforePlay; }
    public void setRemindedBeforePlay(boolean remindedBeforePlay) { this.remindedBeforePlay = remindedBeforePlay; }
    public boolean isWarnedEndingSoon() { return warnedEndingSoon; }
    public void setWarnedEndingSoon(boolean warnedEndingSoon) { this.warnedEndingSoon = warnedEndingSoon; }

    public void addServiceItem(DichVuKho item, int qty, boolean addToBill) {
        if (item == null || qty <= 0) return;
        int cur = serviceQtyMap.containsKey(item.getId()) ? serviceQtyMap.get(item.getId()) : 0;
        serviceQtyMap.put(item.getId(), cur + qty);
        if (addToBill) {
            this.tienDichVu += qty * item.getDonGia();
        } else {
            this.tienDichVuDaTraQR += qty * item.getDonGia();
        }
        rebuildServiceSummary();
    }

    public void rebuildServiceSummary() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, Integer> e : serviceQtyMap.entrySet()) {
            DichVuKho dv = DataStore.findServiceById(e.getKey());
            if (dv != null && e.getValue() > 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(e.getValue()).append("× ").append(dv.getTenMon());
            }
        }
        this.chiTietDichVu = sb.toString();
    }
}
