package com.example.androidapp.model;

public class DichVuKho {
    private int id;
    private String tenMon;
    private int donGia;
    private String donVi;
    private int soLuongTon;
    private String bieuTuong;
    private int soLuongChon;
    private String danhMuc; // "drink" hoặc "gear"
    private int soLuongDaBan;
    private boolean daCanhBaoSapHet;

    public DichVuKho(int id, String tenMon, int donGia, String donVi, int soLuongTon, String bieuTuong) {
        this(id, tenMon, donGia, donVi, soLuongTon, bieuTuong, id <= 2 ? "drink" : "gear", 0);
    }

    public DichVuKho(int id, String tenMon, int donGia, String donVi, int soLuongTon,
                     String bieuTuong, String danhMuc, int soLuongDaBan) {
        this.id = id;
        this.tenMon = tenMon;
        this.donGia = donGia;
        this.donVi = donVi;
        this.soLuongTon = soLuongTon;
        this.bieuTuong = bieuTuong;
        this.soLuongChon = 0;
        this.danhMuc = danhMuc != null ? danhMuc : "drink";
        this.soLuongDaBan = soLuongDaBan;
        this.daCanhBaoSapHet = false;
    }

    public int getId() { return id; }
    public String getTenMon() { return tenMon; }
    public int getDonGia() { return donGia; }
    public void setDonGia(int donGia) { this.donGia = donGia; }
    public String getDonVi() { return donVi; }
    public int getSoLuongTon() { return soLuongTon; }
    public void setSoLuongTon(int soLuongTon) { this.soLuongTon = Math.max(0, soLuongTon); }
    public String getBieuTuong() { return bieuTuong; }
    public int getSoLuongChon() { return soLuongChon; }
    public void setSoLuongChon(int soLuongChon) { this.soLuongChon = Math.max(0, soLuongChon); }
    public String getDanhMuc() { return danhMuc; }
    public void setDanhMuc(String danhMuc) { this.danhMuc = danhMuc; }
    public int getSoLuongDaBan() { return soLuongDaBan; }
    public void setSoLuongDaBan(int soLuongDaBan) { this.soLuongDaBan = Math.max(0, soLuongDaBan); }
    public void addDaBan(int qty) { this.soLuongDaBan += Math.max(0, qty); }
    public boolean isDaCanhBaoSapHet() { return daCanhBaoSapHet; }
    public void setDaCanhBaoSapHet(boolean daCanhBaoSapHet) { this.daCanhBaoSapHet = daCanhBaoSapHet; }
}
