package com.example.androidapp;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatButton;

import com.example.androidapp.model.DataStore;
import com.example.androidapp.model.DichVuKho;
import com.example.androidapp.model.NhanVienUyTin;
import com.example.androidapp.model.ReportExportHelper;
import com.example.androidapp.model.SanCauLong;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

/**
 * Bộ hiển thị đầy đủ Phân quyền 3: CHỦ SÂN / QUẢN LÝ (ADMIN)
 * Bao gồm: Doanh thu theo ngày + Báo cáo Bản đồ nhiệt/Lấp đầy/CSV/PDF + Nhật ký + Xếp hạng/Phản hồi + Xếp ca + Giá giờ động + Khuyến mãi + Kho + Cấu hình VietQR thật.
 */
public class AdminPanelRenderer {

    private final DaviesArenaActivity act;

    public AdminPanelRenderer(DaviesArenaActivity activity) {
        this.act = activity;
    }

    // ==================== TAB 0 ADMIN: DOANH THU | BÁO CÁO | NHẬT KÝ ====================

    public void renderAdminRevenueRoot() {
        if (act.adminRevSubTab == 0) {
            act.setHeaderContent("Tổng quan doanh thu", "Davies Arena • theo ngày", null);
        } else if (act.adminRevSubTab == 1) {
            act.setHeaderContent("Báo cáo vận hành", "Giờ cao điểm • lấp đầy • bán chạy", null);
        } else {
            act.setHeaderContent("Nhật ký thao tác", "Ai đã làm gì, lúc nào", null);
        }

        act.containerDynamicBody.addView(act.createSegmentedBar(
                new String[]{"💰 Doanh thu", "📈 Báo cáo", "🧾 Nhật ký"},
                act.adminRevSubTab,
                new DaviesArenaActivity.OnSegmentSelectListener() {
                    @Override
                    public void onSelect(int idx) {
                        act.adminRevSubTab = idx;
                        act.renderScreen();
                    }
                }));

        if (act.adminRevSubTab == 0) renderRevenueSubTab();
        else if (act.adminRevSubTab == 1) renderReportSubTab();
        else renderAuditLogSubTab();
    }

    private void renderRevenueSubTab() {
        final String selDate = act.adminSelectedDateIso;
        int dIdx = DataStore.getMondayDayIndex(selDate);
        String dayLabel = DataStore.DAYS_SHORT[dIdx] + ", " + DataStore.formatIsoToVN(selDate);

        // 1. Thanh điều hướng ngày hiện đại: nút tròn bo góc trái/phải + pill ngày ở giữa (bỏ dòng chữ phụ)
        LinearLayout navCard = act.createCard();
        navCard.setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10));
        LinearLayout navRow = act.createHorizontalRow();

        TextView btnPrev = createDateNavArrowButton("‹");
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act.adminSelectedDateIso = DataStore.addDaysIso(selDate, -1);
                act.renderScreen();
            }
        });
        navRow.addView(btnPrev);

        LinearLayout centerDate = new LinearLayout(act);
        centerDate.setOrientation(LinearLayout.HORIZONTAL);
        centerDate.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, act.dp(42), 1f);
        cLp.leftMargin = act.dp(10);
        cLp.rightMargin = act.dp(10);
        centerDate.setLayoutParams(cLp);
        centerDate.setPadding(act.dp(14), 0, act.dp(14), 0);

        GradientDrawable centerBg = new GradientDrawable();
        centerBg.setColor(DataStore.isDarkMode ? Color.parseColor("#132D27") : Color.parseColor("#F0FDF9"));
        centerBg.setCornerRadius(act.dp(14));
        centerBg.setStroke(act.dp(1), DataStore.isDarkMode ? Color.parseColor("#245247") : Color.parseColor("#CCFBF1"));
        centerDate.setBackground(centerBg);

        TextView tvDateLbl = new TextView(act);
        tvDateLbl.setText("📅  " + dayLabel + "  ▾");
        tvDateLbl.setTextColor(act.colInk());
        tvDateLbl.setTextSize(14.5f);
        tvDateLbl.setTypeface(null, Typeface.BOLD);
        centerDate.addView(tvDateLbl);

        centerDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act.openIsoDatePicker(selDate, false, new DaviesArenaActivity.IsoDateCallback() {
                    @Override
                    public void onPicked(String iso) {
                        act.adminSelectedDateIso = iso;
                        act.renderScreen();
                    }
                });
            }
        });
        navRow.addView(centerDate);

        TextView btnNext = createDateNavArrowButton("›");
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act.adminSelectedDateIso = DataStore.addDaysIso(selDate, 1);
                act.renderScreen();
            }
        });
        navRow.addView(btnNext);
        navCard.addView(navRow);
        act.containerDynamicBody.addView(navCard);

        // Tính tổng của ngày đang chọn
        final ArrayList<DataStore.HoaDonChiTiet> dayInvoices = new ArrayList<>();
        int cocSum = 0, counterSum = 0, svcSum = 0;
        for (DataStore.HoaDonChiTiet hd : DataStore.listTatCaHoaDon) {
            if (selDate.equals(hd.ngayIso)) {
                dayInvoices.add(hd);
                cocSum += hd.tienCocQR;
                counterSum += hd.tienThuTaiQuay;
                svcSum += hd.tienDichVu;
            }
        }
        final int totalDay = cocSum + counterSum + svcSum;
        final int fCoc = cocSum, fCounter = counterSum, fSvc = svcSum;

        // 2. Thẻ Tổng doanh thu ngày nền xanh đậm (#064E3B) + nút Xem bảng kê
        LinearLayout heroCard = new LinearLayout(act);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(16));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.bottomMargin = act.dp(12);
        heroCard.setLayoutParams(hLp);
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(Color.parseColor("#064E3B"));
        hBg.setCornerRadius(act.dp(22));
        heroCard.setBackground(hBg);

        TextView tvHeroLbl = new TextView(act);
        tvHeroLbl.setText("Tổng doanh thu ngày");
        tvHeroLbl.setTextColor(Color.parseColor("#CCFBF1"));
        tvHeroLbl.setTextSize(12.5f);
        heroCard.addView(tvHeroLbl);

        TextView tvHeroBig = new TextView(act);
        tvHeroBig.setText(act.formatMoney(totalDay));
        tvHeroBig.setTextColor(Color.WHITE);
        tvHeroBig.setTextSize(29f);
        tvHeroBig.setTypeface(null, Typeface.BOLD);
        tvHeroBig.setPadding(0, act.dp(2), 0, act.dp(6));
        heroCard.addView(tvHeroBig);

        LinearLayout heroBot = act.createHorizontalRow();
        TextView tvCnt = new TextView(act);
        tvCnt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvCnt.setText(dayInvoices.size() + " hóa đơn đã thanh toán");
        tvCnt.setTextColor(Color.parseColor("#E6FFFFFF"));
        tvCnt.setTextSize(13f);
        heroBot.addView(tvCnt);

        AppCompatButton btnBangKe = new AppCompatButton(act);
        btnBangKe.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, act.dp(36)));
        btnBangKe.setPadding(act.dp(14), 0, act.dp(14), 0);
        GradientDrawable wBg = new GradientDrawable();
        wBg.setColor(Color.WHITE);
        wBg.setCornerRadius(act.dp(99));
        btnBangKe.setBackground(wBg);
        btnBangKe.setAllCaps(false);
        btnBangKe.setText("Xem bảng kê");
        btnBangKe.setTextColor(Color.parseColor("#064E3B"));
        btnBangKe.setTextSize(12f);
        btnBangKe.setTypeface(null, Typeface.BOLD);
        btnBangKe.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showBangKeModal(selDate, dayInvoices, fCoc, fCounter, fSvc);
            }
        });
        heroBot.addView(btnBangKe);
        heroCard.addView(heroBot);
        act.containerDynamicBody.addView(heroCard);

        // 3. Ba thẻ thành phần: Cọc VietQR | Thu tại quầy | Dịch vụ & Nước
        LinearLayout row2 = new LinearLayout(act);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(createMiniBreakdownCard("Cọc VietQR", cocSum, true));
        row2.addView(createMiniBreakdownCard("Thu tại quầy", counterSum, false));
        act.containerDynamicBody.addView(row2);

        LinearLayout svcCard = act.createCard();
        TextView tvSl = new TextView(act);
        tvSl.setText("Dịch vụ & Nước uống");
        tvSl.setTextColor(act.colMut());
        tvSl.setTextSize(12f);
        svcCard.addView(tvSl);
        TextView tvSv = new TextView(act);
        tvSv.setText(act.formatMoney(svcSum));
        tvSv.setTextColor(act.colBig());
        tvSv.setTextSize(18f);
        tvSv.setTypeface(null, Typeface.BOLD);
        svcCard.addView(tvSv);
        act.containerDynamicBody.addView(svcCard);

        // 4. Biểu đồ cột 7 ngày tương tác (nhấn vào cột thứ nhảy đến hóa đơn ngày đó)
        act.containerDynamicBody.addView(act.createSectionHeading("Doanh thu 7 ngày (nghìn đồng)"));
        String monIso = DataStore.addDaysIso(selDate, -dIdx);
        int maxVal = 1;
        final String[] wkDates = new String[7];
        final int[] wkTotals = new int[7];
        for (int i = 0; i < 7; i++) {
            wkDates[i] = DataStore.addDaysIso(monIso, i);
            int sum = 0;
            for (DataStore.HoaDonChiTiet hd : DataStore.listTatCaHoaDon) {
                if (wkDates[i].equals(hd.ngayIso)) sum += hd.getTongThu();
            }
            wkTotals[i] = sum;
            if (sum > maxVal) maxVal = sum;
        }

        LinearLayout chartCard = act.createCard();
        LinearLayout barRow = new LinearLayout(act);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.BOTTOM);
        barRow.setMinimumHeight(act.dp(152));

        for (int i = 0; i < 7; i++) {
            final String targetIso = wkDates[i];
            boolean isSelected = targetIso.equals(selDate);
            int barH = Math.max(act.dp(8), Math.round((wkTotals[i] / (float) maxVal) * act.dp(98)));

            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            col.setPadding(act.dp(3), 0, act.dp(3), 0);

            View barView = new View(act);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barH);
            bLp.bottomMargin = act.dp(4);
            barView.setLayoutParams(bLp);

            GradientDrawable barBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    isSelected
                            ? new int[]{Color.parseColor("#FBBF24"), Color.parseColor("#D97706")}
                            : new int[]{Color.parseColor("#34D399"), Color.parseColor("#0D9488")});
            barBg.setCornerRadii(new float[]{act.dp(8), act.dp(8), act.dp(8), act.dp(8), act.dp(4), act.dp(4), act.dp(4), act.dp(4)});
            barView.setBackground(barBg);
            col.addView(barView);

            TextView tvDay = new TextView(act);
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setText(DataStore.DAYS_SHORT[i] + "\n" + Math.round(wkTotals[i] / 1000f));
            tvDay.setTextSize(10.2f);
            tvDay.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
            tvDay.setTextColor(isSelected ? Color.parseColor("#D97706") : act.colMut());
            col.addView(tvDay);

            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.adminSelectedDateIso = targetIso;
                    act.pendingScrollToInvoices = true;
                    act.renderScreen();
                }
            });
            barRow.addView(col);
        }
        chartCard.addView(barRow);
        act.containerDynamicBody.addView(chartCard);

        // 5. Danh sách hóa đơn trong ngày + 5 chip lọc (có chip riêng cho Khách vãng lai Section 12.5)
        final TextView tvInvoiceHeading = act.createSectionHeading("Hóa đơn trong ngày (" + DataStore.formatIsoToVN(selDate) + ")");
        act.containerDynamicBody.addView(tvInvoiceHeading);

        LinearLayout filterRow = new LinearLayout(act);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, act.dp(10));
        final String[][] filters = {
                {"all", "Tất cả"},
                {"coc", "Cọc QR"},
                {"counter", "Tại quầy"},
                {"svc", "Dịch vụ"},
                {"walk", "🚶 Vãng lai"}
        };
        for (final String[] f : filters) {
            TextView ch = act.createSelectableChip(f[1], f[0].equals(act.adminInvoiceFilter));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = act.dp(5);
            ch.setLayoutParams(lp);
            ch.setTextSize(11f);
            ch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.adminInvoiceFilter = f[0];
                    act.renderScreen();
                }
            });
            filterRow.addView(ch);
        }
        act.containerDynamicBody.addView(filterRow);

        int shown = 0;
        for (final DataStore.HoaDonChiTiet hd : dayInvoices) {
            if ("coc".equals(act.adminInvoiceFilter) && hd.tienCocQR <= 0) continue;
            if ("counter".equals(act.adminInvoiceFilter) && hd.tienThuTaiQuay <= 0) continue;
            if ("svc".equals(act.adminInvoiceFilter) && hd.tienDichVu <= 0) continue;
            if ("walk".equals(act.adminInvoiceFilter) && !hd.walkin) continue;
            shown++;

            int displayAmount = hd.getTongThu();
            if ("coc".equals(act.adminInvoiceFilter)) displayAmount = hd.tienCocQR;
            else if ("counter".equals(act.adminInvoiceFilter)) displayAmount = hd.tienThuTaiQuay;
            else if ("svc".equals(act.adminInvoiceFilter)) displayAmount = hd.tienDichVu;

            LinearLayout invCard = act.createCard();
            LinearLayout row = act.createHorizontalRow();

            LinearLayout left = new LinearLayout(act);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvT = new TextView(act);
            tvT.setText(hd.maHoaDon + " • " + hd.tenSan + (hd.walkin ? " • 🚶 Vãng lai" : ""));
            tvT.setTextColor(act.colInk());
            tvT.setTextSize(14.5f);
            tvT.setTypeface(null, Typeface.BOLD);
            left.addView(tvT);

            TextView tvS = new TextView(act);
            tvS.setText(String.format(Locale.US, "%02d:00-%02d:00 • %s", hd.gioTu, hd.gioDen, hd.tenKhach));
            tvS.setTextColor(act.colMut());
            tvS.setTextSize(12.2f);
            left.addView(tvS);
            row.addView(left);

            TextView tvVal = new TextView(act);
            tvVal.setText(act.formatMoney(displayAmount));
            tvVal.setTextColor(act.colBig());
            tvVal.setTextSize(15.5f);
            tvVal.setTypeface(null, Typeface.BOLD);
            row.addView(tvVal);

            invCard.addView(row);
            invCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showInvoiceDetailModal(hd);
                }
            });
            act.containerDynamicBody.addView(invCard);
        }

        if (shown == 0) {
            LinearLayout empty = act.createCard();
            TextView tv = new TextView(act);
            tv.setText("Không có hóa đơn nào khớp với bộ lọc ngày này.");
            tv.setTextColor(act.colMut());
            empty.addView(tv);
            act.containerDynamicBody.addView(empty);
        }

        if (act.pendingScrollToInvoices) {
            act.pendingScrollToInvoices = false;
            act.scrollMainContent.post(new Runnable() {
                @Override
                public void run() {
                    act.scrollMainContent.smoothScrollTo(0, tvInvoiceHeading.getTop());
                }
            });
        }
    }

    private TextView createDateNavArrowButton(String symbol) {
        TextView btn = new TextView(act);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(act.dp(42), act.dp(42));
        btn.setLayoutParams(lp);
        btn.setGravity(Gravity.CENTER);
        btn.setText(symbol);
        btn.setTextSize(22f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(DataStore.isDarkMode ? Color.parseColor("#5EEAD4") : Color.parseColor("#0F766E"));
        btn.setPadding(0, 0, 0, act.dp(2));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(DataStore.isDarkMode ? Color.parseColor("#183932") : Color.parseColor("#E6F7F3"));
        bg.setCornerRadius(act.dp(14));
        bg.setStroke(act.dp(1), DataStore.isDarkMode ? Color.parseColor("#2A5E53") : Color.parseColor("#99E6D4"));
        btn.setBackground(bg);
        btn.setElevation(act.dp(2));
        return btn;
    }

    private View createMiniBreakdownCard(String label, int amount, boolean rightMargin) {
        LinearLayout card = act.createCard();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightMargin) lp.rightMargin = act.dp(10);
        lp.bottomMargin = act.dp(12);
        card.setLayoutParams(lp);

        TextView tvL = new TextView(act);
        tvL.setText(label);
        tvL.setTextColor(act.colMut());
        tvL.setTextSize(12f);
        card.addView(tvL);

        TextView tvV = new TextView(act);
        tvV.setText(act.formatMoney(amount));
        tvV.setTextColor(act.colBig());
        tvV.setTextSize(16.5f);
        tvV.setTypeface(null, Typeface.BOLD);
        tvV.setPadding(0, act.dp(2), 0, 0);
        card.addView(tvV);
        return card;
    }

    private void showBangKeModal(String dateIso, ArrayList<DataStore.HoaDonChiTiet> list, int coc, int counter, int svc) {
        LinearLayout root = act.createModalRoot("Bảng kê " + DataStore.formatIsoToVN(dateIso));

        LinearLayout box = act.createSoftMintBox();
        for (DataStore.HoaDonChiTiet x : list) {
            box.addView(act.createKeyValueRow(
                    x.maHoaDon + " (" + x.tenSan + ")",
                    String.format(Locale.US, "Cọc %dk | Quầy %dk | DV %dk = %dk",
                            x.tienCocQR / 1000, x.tienThuTaiQuay / 1000, x.tienDichVu / 1000, x.getTongThu() / 1000),
                    false));
        }
        box.addView(act.createKeyValueRow("TỔNG CỘNG NGÀY", act.formatMoney(coc + counter + svc), true));
        root.addView(box);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showInvoiceDetailModal(DataStore.HoaDonChiTiet x) {
        LinearLayout root = act.createModalRoot("Phiếu thu " + x.maHoaDon);
        LinearLayout box = act.createSoftMintBox();
        box.addView(act.createKeyValueRow("Ngày", DataStore.formatIsoToVN(x.ngayIso), false));
        box.addView(act.createKeyValueRow("Sân", x.tenSan, false));
        box.addView(act.createKeyValueRow("Giờ chơi", String.format(Locale.US, "%02d:00 - %02d:00", x.gioTu, x.gioDen), false));
        box.addView(act.createKeyValueRow("Khách hàng", x.tenKhach, false));
        if (x.walkin) {
            box.addView(act.createKeyValueRow("Loại khách", "🚶 Khách vãng lai" + (!x.sdtKhach.isEmpty() ? " • " + x.sdtKhach : ""), false));
        }
        box.addView(act.createKeyValueRow("Thu ngân", x.nhanVienThu, false));
        box.addView(act.createKeyValueRow("Cọc VietQR", act.formatMoney(x.tienCocQR), false));
        box.addView(act.createKeyValueRow("Thu tại quầy", act.formatMoney(x.tienThuTaiQuay), false));
        box.addView(act.createKeyValueRow("Dịch vụ & Nước", act.formatMoney(x.tienDichVu), false));
        box.addView(act.createKeyValueRow("TỔNG CỘNG", act.formatMoney(x.getTongThu()), true));
        root.addView(box);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    // ==================== MỤC 2 BÁO CÁO: BẢN ĐỒ NHIỆT + VÃNG LAI + LẤP ĐẦY + CSV/PDF ====================

    private void renderReportSubTab() {
        // 1. Bản đồ nhiệt giờ chơi (7 thứ × 16 giờ: 6h..21h)
        int[][] heat = new int[7][16];
        int maxHeat = 1;
        for (DataStore.HoaDonChiTiet x : DataStore.listTatCaHoaDon) {
            int d = DataStore.getMondayDayIndex(x.ngayIso);
            for (int h = x.gioTu; h < x.gioDen; h++) {
                if (h >= 6 && h < 22) {
                    heat[d][h - 6]++;
                    if (heat[d][h - 6] > maxHeat) maxHeat = heat[d][h - 6];
                }
            }
        }

        ArrayList<int[]> peakList = new ArrayList<>();
        for (int d = 0; d < 7; d++) {
            for (int hi = 0; hi < 16; hi++) {
                if (heat[d][hi] > 0) peakList.add(new int[]{heat[d][hi], d, hi + 6});
            }
        }
        Collections.sort(peakList, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                return Integer.compare(b[0], a[0]);
            }
        });

        LinearLayout hmCard = act.createCard();
        TextView tvHmTitle = new TextView(act);
        tvHmTitle.setText("Bản đồ nhiệt giờ chơi (Thứ × Giờ 06h–21h)");
        tvHmTitle.setTextColor(act.colInk());
        tvHmTitle.setTypeface(null, Typeface.BOLD);
        tvHmTitle.setPadding(0, 0, 0, act.dp(6));
        hmCard.addView(tvHmTitle);

        // Hàng nhãn giờ
        LinearLayout hrHeader = new LinearLayout(act);
        hrHeader.setOrientation(LinearLayout.HORIZONTAL);
        TextView padCorner = new TextView(act);
        padCorner.setLayoutParams(new LinearLayout.LayoutParams(act.dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
        hrHeader.addView(padCorner);
        for (int i = 0; i < 16; i++) {
            int h = 6 + i;
            TextView th = new TextView(act);
            th.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            th.setGravity(Gravity.CENTER);
            th.setText(h % 3 == 0 ? String.valueOf(h) : "");
            th.setTextSize(8.5f);
            th.setTextColor(act.colMut());
            hrHeader.addView(th);
        }
        hmCard.addView(hrHeader);

        for (int d = 0; d < 7; d++) {
            LinearLayout rRow = new LinearLayout(act);
            rRow.setOrientation(LinearLayout.HORIZONTAL);
            rRow.setGravity(Gravity.CENTER_VERTICAL);
            rRow.setPadding(0, act.dp(1), 0, act.dp(1));

            TextView tvD = new TextView(act);
            tvD.setLayoutParams(new LinearLayout.LayoutParams(act.dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
            tvD.setText(DataStore.DAYS_SHORT[d]);
            tvD.setTextSize(9.5f);
            tvD.setTypeface(null, Typeface.BOLD);
            tvD.setTextColor(act.colInk());
            rRow.addView(tvD);

            for (int hi = 0; hi < 16; hi++) {
                int v = heat[d][hi];
                int alpha = v == 0 ? 22 : Math.min(255, 55 + (v * 200 / maxHeat));
                View cell = new View(act);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, act.dp(15), 1f);
                clp.setMargins(act.dp(1), act.dp(1), act.dp(1), act.dp(1));
                cell.setLayoutParams(clp);
                GradientDrawable cbg = new GradientDrawable();
                cbg.setCornerRadius(act.dp(3));
                cbg.setColor(Color.argb(alpha, 16, 185, 129));
                cell.setBackground(cbg);
                rRow.addView(cell);
            }
            hmCard.addView(rRow);
        }

        StringBuilder topSb = new StringBuilder("Cao điểm nhất: ");
        for (int i = 0; i < Math.min(3, peakList.size()); i++) {
            int[] p = peakList.get(i);
            if (i > 0) topSb.append(" • ");
            topSb.append(DataStore.DAYS_SHORT[p[1]]).append(" ").append(p[2]).append("h (").append(p[0]).append(" lượt)");
        }
        hmCard.addView(act.createMintNote(topSb.toString()));
        act.containerDynamicBody.addView(hmCard);

        // 2. Thẻ Khách vãng lai (7 ngày qua - Section 12.5)
        String today = DataStore.getRealTodayIso();
        String from7 = DataStore.addDaysIso(today, -6);
        int walkCount = 0;
        int walkRev = 0;
        for (DataStore.HoaDonChiTiet x : DataStore.listTatCaHoaDon) {
            if (x.walkin && x.ngayIso.compareTo(from7) >= 0 && x.ngayIso.compareTo(today) <= 0) {
                walkCount++;
                walkRev += x.getTongThu();
            }
        }
        LinearLayout walkCard = act.createCard();
        TextView tvWt = new TextView(act);
        tvWt.setText("🚶 Khách vãng lai (7 ngày qua)");
        tvWt.setTextColor(act.colInk());
        tvWt.setTypeface(null, Typeface.BOLD);
        walkCard.addView(tvWt);
        walkCard.addView(act.createKeyValueRow("Số lượt chơi ngay", walkCount + " lượt", false));
        walkCard.addView(act.createKeyValueRow("Doanh thu vãng lai", act.formatMoney(walkRev), true));
        act.containerDynamicBody.addView(walkCard);

        // 3. Tỷ lệ lấp đầy từng sân 7 ngày qua (giờ chơi / 112 giờ khả dụng)
        LinearLayout occCard = act.createCard();
        TextView tvOcc = new TextView(act);
        tvOcc.setText("Tỷ lệ lấp đầy từng sân (7 ngày qua)");
        tvOcc.setTextColor(act.colInk());
        tvOcc.setTypeface(null, Typeface.BOLD);
        occCard.addView(tvOcc);

        for (SanCauLong c : DataStore.listSan) {
            int playedHours = 0;
            for (DataStore.HoaDonChiTiet x : DataStore.listTatCaHoaDon) {
                if (x.courtId == c.getId() && x.ngayIso.compareTo(from7) >= 0 && x.ngayIso.compareTo(today) <= 0) {
                    playedHours += Math.max(0, x.gioDen - x.gioTu);
                }
            }
            int pct = Math.min(100, Math.round(playedHours * 100f / 112f));
            String label = c.getTenSan() + (pct < 25 ? " • ế khách" : "");
            occCard.addView(act.createKeyValueRow(label, pct + "%", false));
            occCard.addView(act.createProgressBarView(pct));
        }
        act.containerDynamicBody.addView(occCard);

        // 4. Món bán chạy & đề xuất nhập kho khi tồn < 20
        LinearLayout soldCard = act.createCard();
        TextView tvSold = new TextView(act);
        tvSold.setText("Món bán chạy & Cảnh báo tồn kho");
        tvSold.setTextColor(act.colInk());
        tvSold.setTypeface(null, Typeface.BOLD);
        soldCard.addView(tvSold);

        ArrayList<DichVuKho> sortedItems = new ArrayList<>(DataStore.listDichVu);
        Collections.sort(sortedItems, new Comparator<DichVuKho>() {
            @Override
            public int compare(DichVuKho a, DichVuKho b) {
                return Integer.compare(b.getSoLuongDaBan(), a.getSoLuongDaBan());
            }
        });
        int maxSold = 1;
        for (DichVuKho x : sortedItems) {
            if (x.getSoLuongDaBan() > maxSold) maxSold = x.getSoLuongDaBan();
        }
        for (DichVuKho x : sortedItems) {
            soldCard.addView(act.createKeyValueRow(x.getBieuTuong() + " " + x.getTenMon(),
                    "Đã bán " + x.getSoLuongDaBan() + " " + x.getDonVi(), false));
            soldCard.addView(act.createProgressBarView(x.getSoLuongDaBan() * 100 / maxSold));
            if (x.getSoLuongTon() < 20) {
                int suggest = Math.max(20, (int) Math.ceil(x.getSoLuongDaBan() / 2.0));
                TextView warn = act.createMintNote("⚠️ Sắp hết (tồn " + x.getSoLuongTon() + ") – đề xuất nhập thêm +" + suggest + " " + x.getDonVi());
                warn.setTextColor(Color.parseColor("#DC2626"));
                soldCard.addView(warn);
            }
        }
        act.containerDynamicBody.addView(soldCard);

        // 5. Xuất Excel (CSV thật UTF-8 BOM) & Xuất PDF thật (Android PrintManager)
        LinearLayout expRow = new LinearLayout(act);
        expRow.setOrientation(LinearLayout.HORIZONTAL);

        AppCompatButton btnCsv = act.createOutlineButton("📊 Xuất Excel (CSV)");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, act.dp(44), 1f);
        l1.rightMargin = act.dp(8);
        btnCsv.setLayoutParams(l1);
        btnCsv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showExportCsvModal();
            }
        });

        AppCompatButton btnPdf = act.createOutlineButton("📄 Xuất PDF");
        btnPdf.setLayoutParams(new LinearLayout.LayoutParams(0, act.dp(44), 1f));
        btnPdf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ReportExportHelper.printRevenuePdfReport(act);
            }
        });

        expRow.addView(btnCsv);
        expRow.addView(btnPdf);
        act.containerDynamicBody.addView(expRow);
    }

    private void showExportCsvModal() {
        final String csv = ReportExportHelper.buildInvoicesCsvContent();
        final File savedFile = ReportExportHelper.saveCsvToAppFiles(act, csv);

        LinearLayout root = act.createModalRoot("Xuất dữ liệu Excel (CSV)");
        if (savedFile != null) {
            root.addView(act.createMintNote("✅ Đã lưu file CSV chuẩn UTF-8 BOM tại:\n" + savedFile.getAbsolutePath()));
        }

        EditText edtCsv = act.createStyledEditText(csv, "");
        edtCsv.setMaxLines(8);
        edtCsv.setKeyListener(null);
        root.addView(edtCsv);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnCopy = act.createPrimaryButton("Sao chép dữ liệu CSV");
        btnCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ReportExportHelper.copyToClipboard(act, "DaviesArena CSV", csv);
                dlg.dismiss();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã sao chép & lưu CSV",
                        new String[][]{
                                {"Dán vào", "Microsoft Excel hoặc Google Sheets"},
                                {"Tệp đã lưu", savedFile != null ? savedFile.getName() : "Bộ nhớ tạm"}
                        }, "Hoàn tất", null);
            }
        });
        root.addView(btnCopy);

        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void renderAuditLogSubTab() {
        for (DataStore.AuditLogItem log : DataStore.listAuditLogs) {
            LinearLayout card = act.createCard();
            LinearLayout top = act.createHorizontalRow();
            TextView tvA = new TextView(act);
            tvA.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvA.setText(log.action);
            tvA.setTextColor(act.colInk());
            tvA.setTypeface(null, Typeface.BOLD);
            top.addView(tvA);

            TextView tvT = new TextView(act);
            tvT.setText(log.timeStr);
            tvT.setTextColor(act.colMut());
            tvT.setTextSize(11.5f);
            top.addView(tvT);
            card.addView(top);

            TextView tvD = new TextView(act);
            tvD.setText(log.detail);
            tvD.setTextColor(act.colInk());
            tvD.setPadding(0, act.dp(4), 0, act.dp(4));
            card.addView(tvD);

            TextView tvWho = new TextView(act);
            tvWho.setText("👤 " + log.who + " • " + log.roleLabel);
            tvWho.setTextColor(act.colMut());
            tvWho.setTextSize(11.8f);
            card.addView(tvWho);

            act.containerDynamicBody.addView(card);
        }
    }

    // ==================== TAB 1 ADMIN: XẾP HẠNG & XẾP CA NHÂN VIÊN ====================

    public void renderAdminRankAndShiftRoot() {
        if (act.adminRankSubTab == 0) {
            act.setHeaderContent("Bảng xếp hạng", "Nhân viên theo số sao trung bình", null);
        } else {
            act.setHeaderContent("Xếp ca nhân viên", "Phân ca theo ngày trong tuần", null);
        }

        act.containerDynamicBody.addView(act.createSegmentedBar(
                new String[]{"🏆 Bảng xếp hạng", "📅 Xếp ca nhân viên"},
                act.adminRankSubTab,
                new DaviesArenaActivity.OnSegmentSelectListener() {
                    @Override
                    public void onSelect(int idx) {
                        act.adminRankSubTab = idx;
                        act.renderScreen();
                    }
                }));

        if (act.adminRankSubTab == 0) renderLeaderboardSubTab();
        else renderShiftScheduleSubTab();
    }

    private void renderLeaderboardSubTab() {
        ArrayList<NhanVienUyTin> sorted = new ArrayList<>(DataStore.listNhanVien);
        Collections.sort(sorted, new Comparator<NhanVienUyTin>() {
            @Override
            public int compare(NhanVienUyTin a, NhanVienUyTin b) {
                return Double.compare(b.getDiemTrungBinh(), a.getDiemTrungBinh());
            }
        });

        String[] medals = {"🥇", "🥈", "🥉"};
        for (int i = 0; i < sorted.size(); i++) {
            final int rank = i + 1;
            final NhanVienUyTin nv = sorted.get(i);
            final int realStaffIdx = DataStore.listNhanVien.indexOf(nv);

            LinearLayout card = act.createCard();
            LinearLayout row = act.createHorizontalRow();

            TextView tvMedal = new TextView(act);
            tvMedal.setText(i < 3 ? medals[i] : "🏅");
            tvMedal.setTextSize(25f);
            tvMedal.setPadding(0, 0, act.dp(10), 0);
            row.addView(tvMedal);

            LinearLayout info = new LinearLayout(act);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvN = new TextView(act);
            tvN.setText("Hạng " + rank + ": " + nv.getHoTen());
            tvN.setTextColor(act.colInk());
            tvN.setTextSize(15f);
            tvN.setTypeface(null, Typeface.BOLD);
            info.addView(tvN);

            TextView tvV = new TextView(act);
            tvV.setText(nv.getSoLuotDanhGia() + " lượt đánh giá");
            tvV.setTextColor(act.colMut());
            tvV.setTextSize(12.2f);
            info.addView(tvV);
            row.addView(info);

            TextView tvAvg = new TextView(act);
            tvAvg.setText(String.format(Locale.US, "%.1f ⭐", nv.getDiemTrungBinh()));
            tvAvg.setTextColor(act.colBig());
            tvAvg.setTextSize(18f);
            tvAvg.setTypeface(null, Typeface.BOLD);
            row.addView(tvAvg);

            card.addView(row);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showStaffKpiModal(nv, realStaffIdx);
                }
            });
            act.containerDynamicBody.addView(card);
        }

        act.containerDynamicBody.addView(act.createSectionHeading("Lịch sử đánh giá khách hàng (Chạm để phản hồi)"));
        for (final DataStore.ReviewItem r : DataStore.listReview) {
            act.containerDynamicBody.addView(act.buildReviewCardView(r, true, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAdminReviewReplyModal(r);
                }
            }));
        }
    }

    private void showStaffKpiModal(final NhanVienUyTin nv, int staffIdx) {
        int weeklyShifts = 0;
        for (DataStore.ShiftDaySchedule s : DataStore.listLichPhanCa) {
            for (int k : s.staffIndices) {
                if (k == staffIdx) weeklyShifts++;
            }
        }

        LinearLayout root = act.createModalRoot("Hồ sơ KPI – " + nv.getHoTen());
        LinearLayout box = act.createSoftMintBox();
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView tvScore = new TextView(act);
        tvScore.setText(String.format(Locale.US, "%.1f ⭐", nv.getDiemTrungBinh()));
        tvScore.setTextColor(act.colBig());
        tvScore.setTextSize(32f);
        tvScore.setTypeface(null, Typeface.BOLD);
        box.addView(tvScore);

        TextView tvSub = new TextView(act);
        tvSub.setText(nv.getSoLuotDanhGia() + " lượt đánh giá • " + weeklyShifts + " ca/tuần");
        tvSub.setTextColor(act.colInk());
        box.addView(tvSub);
        root.addView(box);

        final AlertDialog dlg = act.createBottomModal(root);

        AppCompatButton btnReward = act.createPrimaryButton("🏅 Ghi nhận thưởng KPI (200.000đ)");
        btnReward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                        "Thưởng KPI nhân viên", nv.getHoTen() + " • 200.000đ");
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã ghi nhận thưởng KPI",
                        new String[][]{{"Nhân viên", nv.getHoTen()}, {"Mức thưởng", "200.000đ"}}, "Hoàn tất", null);
            }
        });
        root.addView(btnReward);

        AppCompatButton btnRemind = act.createOutlineButton("📩 Gửi nhắc nhở cải thiện phục vụ");
        btnRemind.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                act.notifyRoleWithPush("STAFF", "Nhắc nhở từ Chủ sân", "Đề nghị " + nv.getHoTen() + " chú ý tốc độ làm thủ tục tại quầy.");
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_INFO, "Đã gửi nhắc nhở",
                        new String[][]{{"Nhân viên", nv.getHoTen()}}, "Đã hiểu", null);
            }
        });
        root.addView(btnRemind);

        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAdminReviewReplyModal(final DataStore.ReviewItem r) {
        LinearLayout root = act.createModalRoot("Đánh giá & Phản hồi khách hàng");
        root.addView(act.buildReviewCardView(r, true, null));

        root.addView(act.createFieldLabel("Phản hồi của Chủ sân (hiển thị công khai & báo cho khách)"));
        final EditText edtReply = act.createStyledEditText(r.adminReply, "Cảm ơn bạn đã góp ý cho Davies Arena...");
        root.addView(edtReply);

        final AlertDialog dlg = act.createBottomModal(root);

        AppCompatButton btnSend = act.createPrimaryButton("Gửi phản hồi");
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String rep = edtReply.getText().toString().trim();
                if (rep.isEmpty()) {
                    UiPopupHelper.showWarning(act, "Chưa nhập phản hồi", "Vui lòng nhập nội dung phản hồi gửi khách hàng.");
                    return;
                }
                r.adminReply = rep;
                act.notifyRoleWithPush("CUSTOMER", "Chủ sân đã phản hồi đánh giá của bạn", rep);
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân", "Phản hồi đánh giá", "Cho khách " + r.customerName);
                dlg.dismiss();
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã gửi phản hồi",
                        new String[][]{{"Khách hàng", r.customerName}}, "Hoàn tất", null);
            }
        });
        root.addView(btnSend);

        if (r.stars <= 2 && !r.resolved) {
            AppCompatButton btnResolve = act.createOutlineButton("✅ Đánh dấu đã xử lý khiếu nại");
            btnResolve.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    r.resolved = true;
                    DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân", "Xử lý khiếu nại", "Đánh giá của " + r.customerName);
                    dlg.dismiss();
                    act.renderScreen();
                    UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã xử lý khiếu nại",
                            new String[][]{{"Khách hàng", r.customerName}, {"Nhân viên", r.staffName}}, "Hoàn tất", null);
                }
            });
            root.addView(btnResolve);
        }

        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void renderShiftScheduleSubTab() {
        final DataStore.ShiftDaySchedule curDay = DataStore.listLichPhanCa.get(act.adminShiftDayIdx);

        LinearLayout card = act.createCard();
        LinearLayout wkRow = new LinearLayout(act);
        wkRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 7; i++) {
            final int dIdx = i;
            boolean on = (i == act.adminShiftDayIdx);
            TextView b = new TextView(act);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, act.dp(38), 1f);
            if (i < 6) lp.rightMargin = act.dp(4);
            b.setLayoutParams(lp);
            b.setGravity(Gravity.CENTER);
            b.setText(DataStore.DAYS_SHORT[i]);
            b.setTextSize(12f);
            b.setTypeface(null, Typeface.BOLD);
            b.setTextColor(on ? Color.WHITE : act.colInk());
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(act.dp(12));
            bg.setColor(on ? Color.parseColor("#10B981") : act.colInputBg());
            bg.setStroke(act.dp(1), on ? Color.parseColor("#10B981") : act.colBorder());
            b.setBackground(bg);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.adminShiftDayIdx = dIdx;
                    act.renderScreen();
                }
            });
            wkRow.addView(b);
        }
        card.addView(wkRow);

        final ArrayList<String> staffNames = new ArrayList<>();
        for (NhanVienUyTin nv : DataStore.listNhanVien) staffNames.add(nv.getHoTen());

        for (int s = 0; s < 3; s++) {
            final int slot = s;
            card.addView(act.createFieldLabel(DataStore.SHIFT_SLOTS[s][0] + " • " + DataStore.SHIFT_SLOTS[s][1]));
            card.addView(act.createStyledSpinner(staffNames, curDay.staffIndices[s], new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    curDay.staffIndices[slot] = position;
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {}
            }));
        }

        card.addView(act.createFieldLabel("Ghi chú ca trực"));
        final EditText edtNote = act.createStyledEditText(curDay.ghiChuCa, "Ví dụ: Cuối tuần đông khách");
        card.addView(edtNote);

        AppCompatButton btnSave = act.createPrimaryButton("Lưu lịch phân ca");
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                curDay.ghiChuCa = edtNote.getText().toString().trim();
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                        "Cập nhật phân ca", curDay.tenThuDayDu + " (" + curDay.thu + ")");
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã lưu phân ca",
                        new String[][]{
                                {"Ngày", curDay.tenThuDayDu},
                                {"Ca Sáng", staffNames.get(curDay.staffIndices[0])},
                                {"Ca Chiều", staffNames.get(curDay.staffIndices[1])},
                                {"Ca Tối", staffNames.get(curDay.staffIndices[2])}
                        }, "Hoàn tất", null);
            }
        });
        card.addView(btnSave);
        act.containerDynamicBody.addView(card);

        // Bảng tổng hợp cả tuần (T2..CN × Sáng / Chiều / Tối)
        act.containerDynamicBody.addView(act.createSectionHeading("Bảng tổng hợp cả tuần"));
        LinearLayout tblCard = act.createCard();
        tblCard.addView(buildTableRow("Thứ", "Sáng", "Chiều", "Tối", true));
        for (int i = 0; i < 7; i++) {
            DataStore.ShiftDaySchedule s = DataStore.listLichPhanCa.get(i);
            tblCard.addView(buildTableRow(
                    s.thu,
                    shortLastName(staffNames.get(s.staffIndices[0])),
                    shortLastName(staffNames.get(s.staffIndices[1])),
                    shortLastName(staffNames.get(s.staffIndices[2])),
                    false));
        }
        act.containerDynamicBody.addView(tblCard);
    }

    private String shortLastName(String fullName) {
        String[] p = fullName.trim().split("\\s+");
        return p[p.length - 1];
    }

    private View buildTableRow(String c0, String c1, String c2, String c3, boolean isHeader) {
        LinearLayout row = act.createHorizontalRow();
        row.setPadding(0, act.dp(6), 0, act.dp(6));
        String[] cols = {c0, c1, c2, c3};
        float[] weights = {0.7f, 1.1f, 1.1f, 1.1f};
        for (int i = 0; i < 4; i++) {
            TextView tv = new TextView(act);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weights[i]));
            tv.setText(cols[i]);
            tv.setTextSize(12.5f);
            tv.setTypeface(null, (isHeader || i == 0) ? Typeface.BOLD : Typeface.NORMAL);
            tv.setTextColor(isHeader ? act.colMut() : act.colInk());
            row.addView(tv);
        }
        return row;
    }

    // ==================== TAB 2 ADMIN: SÂN & VIETQR | GIÁ GIỜ | KHUYẾN MÃI ====================

    public void renderAdminCourtAndPromoRoot() {
        if (act.adminCourtSubTab == 0) {
            act.setHeaderContent("Quản lý sân & giá", "Thêm sân, đổi giá, bảo trì & VietQR", null);
        } else if (act.adminCourtSubTab == 1) {
            act.setHeaderContent("Giá theo khung giờ", "Cao điểm • giờ vắng • cuối tuần", null);
        } else {
            act.setHeaderContent("Khuyến mãi & Hạng VIP", "Mã giảm giá và quyền lợi thành viên", null);
        }

        act.containerDynamicBody.addView(act.createSegmentedBar(
                new String[]{"🏟️ Sân", "⏰ Giá giờ", "🎟️ Khuyến mãi"},
                act.adminCourtSubTab,
                new DaviesArenaActivity.OnSegmentSelectListener() {
                    @Override
                    public void onSelect(int idx) {
                        act.adminCourtSubTab = idx;
                        act.renderScreen();
                    }
                }));

        if (act.adminCourtSubTab == 0) renderCourtsListSubTab();
        else if (act.adminCourtSubTab == 1) renderDynamicPricingSubTab();
        else renderPromotionsSubTab();
    }

    private void renderCourtsListSubTab() {
        // Thẻ Cấu hình tài khoản nhận tiền VietQR thật (Napas247)
        LinearLayout bankCard = act.createCard();
        LinearLayout bTop = act.createHorizontalRow();
        TextView tvBt = new TextView(act);
        tvBt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvBt.setText("🏦 Tài khoản nhận VietQR (Napas247 thật)");
        tvBt.setTextColor(act.colInk());
        tvBt.setTypeface(null, Typeface.BOLD);
        bTop.addView(tvBt);
        bTop.addView(act.createStatusPill("Đang kích hoạt", "DA_COC"));
        bankCard.addView(bTop);

        bankCard.addView(act.createMintNote(DataStore.bankShortName + " • STK: " + DataStore.bankAccountNo
                + "\nChủ TK: " + DataStore.bankAccountName));

        AppCompatButton btnCfgBank = act.createOutlineButton("Đổi Số tài khoản Ngân hàng nhận QR thật");
        btnCfgBank.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showConfigureRealBankQrModal();
            }
        });
        bankCard.addView(btnCfgBank);
        act.containerDynamicBody.addView(bankCard);

        // Danh sách các sân
        for (final SanCauLong c : DataStore.listSan) {
            LinearLayout card = act.createCard();
            LinearLayout top = act.createHorizontalRow();

            TextView tvN = new TextView(act);
            tvN.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvN.setText(c.getTenSan());
            tvN.setTextColor(act.colInk());
            tvN.setTextSize(16f);
            tvN.setTypeface(null, Typeface.BOLD);
            top.addView(tvN);
            top.addView(act.createStatusPill(act.getCourtStatusLabel(c.getTrangThai()), c.getTrangThai()));
            card.addView(top);

            card.addView(act.createFieldLabel("Giá thuê gốc mỗi giờ (VNĐ)"));
            LinearLayout pRow = act.createHorizontalRow();
            final EditText edtP = act.createStyledEditText(String.valueOf(c.getGiaMoiGio()), "80000");
            edtP.setInputType(InputType.TYPE_CLASS_NUMBER);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            elp.rightMargin = act.dp(8);
            edtP.setLayoutParams(elp);
            pRow.addView(edtP);

            AppCompatButton btnSave = act.createSmallButton("Lưu giá");
            btnSave.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        int np = Math.max(0, Integer.parseInt(edtP.getText().toString().trim()));
                        c.setGiaMoiGio(np);
                        act.sqlHelper.updateCourtAsync(c.getId(), np, c.getTrangThai());
                        DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                                "Đổi giá sân", c.getTenSan() + " → " + act.formatMoney(np) + "/giờ");
                        UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã lưu giá thuê",
                                new String[][]{{"Sân", c.getTenSan()}, {"Giá mới", act.formatMoney(np) + "/giờ"}}, "Hoàn tất", null);
                    } catch (Exception e) {
                        UiPopupHelper.showError(act, "Giá không hợp lệ", "Vui lòng nhập số nguyên hợp lệ.");
                    }
                }
            });
            pRow.addView(btnSave);
            card.addView(pRow);

            boolean isMaint = "BAO_TRI".equals(c.getTrangThai());
            AppCompatButton btnMaint = isMaint
                    ? act.createPrimaryButton("Kết thúc bảo trì")
                    : act.createOutlineButton("Bật chế độ Bảo trì");
            btnMaint.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if ("BAO_TRI".equals(c.getTrangThai())) {
                        c.setTrangThai("TRONG");
                        act.sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "TRONG");
                    } else if ("TRONG".equals(c.getTrangThai())) {
                        c.setTrangThai("BAO_TRI");
                        act.sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "BAO_TRI");
                    } else {
                        UiPopupHelper.showWarning(act, "Chưa thể bảo trì", "Sân đang có khách chơi hoặc đang giữ chỗ cọc 30%.");
                        return;
                    }
                    DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                            "Bảo trì sân", c.getTenSan() + " → " + act.getCourtStatusLabel(c.getTrangThai()));
                    act.renderScreen();
                }
            });
            card.addView(btnMaint);
            act.containerDynamicBody.addView(card);
        }

        AppCompatButton btnNewCourt = act.createPrimaryButton("+ Thêm sân mới");
        btnNewCourt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showNewCourtModal();
            }
        });
        act.containerDynamicBody.addView(btnNewCourt);
    }

    private void showConfigureRealBankQrModal() {
        LinearLayout root = act.createModalRoot("🏦 Cấu hình VietQR thật (Napas247)");
        root.addView(act.createMintNote("Nhập đúng Ngân hàng & Số tài khoản thật của bạn: khi dùng App Ngân hàng trên điện thoại quét màn hình sẽ tự điền đúng Tên người nhận, Số tiền & Nội dung CK!"));

        ArrayList<String> bankLabels = new ArrayList<>();
        int curBankIdx = 0;
        for (int i = 0; i < DataStore.SUPPORTED_BANKS.length; i++) {
            if (DataStore.SUPPORTED_BANKS[i][0].equals(DataStore.bankBin)) curBankIdx = i;
            bankLabels.add(DataStore.SUPPORTED_BANKS[i][1] + " (BIN " + DataStore.SUPPORTED_BANKS[i][0] + ")");
        }
        final int[] pickedBank = {curBankIdx};
        root.addView(act.createFieldLabel("Ngân hàng thụ hưởng"));
        root.addView(act.createStyledSpinner(bankLabels, curBankIdx, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                pickedBank[0] = position;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        root.addView(act.createFieldLabel("Số tài khoản nhận tiền"));
        final EditText edtAcc = act.createStyledEditText(DataStore.bankAccountNo, "Nhập số tài khoản thật");
        edtAcc.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(edtAcc);

        root.addView(act.createFieldLabel("Tên chủ tài khoản (không dấu)"));
        final EditText edtHolder = act.createStyledEditText(DataStore.bankAccountName, "NGUYEN VAN A");
        root.addView(edtHolder);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnSave = act.createPrimaryButton("Lưu cấu hình VietQR");
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String acc = edtAcc.getText().toString().trim();
                String holder = edtHolder.getText().toString().trim().toUpperCase(Locale.US);
                if (acc.isEmpty()) return;
                DataStore.bankBin = DataStore.SUPPORTED_BANKS[pickedBank[0]][0];
                DataStore.bankShortName = DataStore.SUPPORTED_BANKS[pickedBank[0]][1];
                DataStore.bankAccountNo = acc;
                if (!holder.isEmpty()) DataStore.bankAccountName = holder;
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                        "Cấu hình VietQR", DataStore.bankShortName + " • " + DataStore.bankAccountNo);
                dlg.dismiss();
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã cập nhật tài khoản VietQR",
                        new String[][]{
                                {"Ngân hàng", DataStore.bankShortName},
                                {"Số tài khoản", DataStore.bankAccountNo},
                                {"Chủ TK", DataStore.bankAccountName}
                        }, "Hoàn tất", null);
            }
        });
        root.addView(btnSave);

        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showNewCourtModal() {
        final int nextNo = DataStore.listSan.size() + 1;
        LinearLayout root = act.createModalRoot("Tạo sân mới");
        root.addView(act.createFieldLabel("Tên sân"));
        final EditText edtN = act.createStyledEditText("Sân " + nextNo, "VD: Sân 7");
        root.addView(edtN);
        root.addView(act.createFieldLabel("Giá thuê mỗi giờ (VNĐ)"));
        final EditText edtP = act.createStyledEditText("80000", "80000");
        edtP.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(edtP);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnAdd = act.createPrimaryButton("Tạo sân & Đồng bộ SQL Server");
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = edtN.getText().toString().trim();
                if (n.isEmpty()) n = "Sân " + nextNo;
                int p = 80000;
                try {
                    p = Math.max(1000, Integer.parseInt(edtP.getText().toString().trim()));
                } catch (Exception ignored) {}
                DataStore.listSan.add(new SanCauLong(nextNo, n, "Sân tiêu chuẩn mới", p, 5.0, "TRONG"));
                act.sqlHelper.addCourtAsync(n, p);
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân", "Tạo sân mới", n);
                dlg.dismiss();
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã tạo sân mới",
                        new String[][]{{"Tên sân", n}, {"Đơn giá", act.formatMoney(p) + "/giờ"}}, "Hoàn tất", null);
            }
        });
        root.addView(btnAdd);

        AppCompatButton btnCancel = act.createOutlineButton("Hủy");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }

    private void renderDynamicPricingSubTab() {
        final DataStore.DynamicPricingConfig pr = DataStore.pricingConfig;
        LinearLayout card = act.createCard();

        LinearLayout swRow = act.createHorizontalRow();
        TextView tvSw = new TextView(act);
        tvSw.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvSw.setText("Bật giá theo khung giờ");
        tvSw.setTextColor(act.colInk());
        tvSw.setTypeface(null, Typeface.BOLD);
        swRow.addView(tvSw);

        final Switch swOn = new Switch(act);
        swOn.setChecked(pr.enabled);
        swRow.addView(swOn);
        card.addView(swRow);

        card.addView(act.createFieldLabel("Giờ cao điểm: Từ giờ – Đến giờ – Tăng (%)"));
        final EditText[] peakEdts = addThreeNumberInputs(card, pr.peakFrom, pr.peakTo, pr.peakPct);

        card.addView(act.createFieldLabel("Giờ vắng: Từ giờ – Đến giờ – Giảm (%)"));
        final EditText[] offEdts = addThreeNumberInputs(card, pr.offFrom, pr.offTo, pr.offPct);

        card.addView(act.createFieldLabel("Cuối tuần (T7, CN) tăng thêm (%)"));
        final EditText edtWe = act.createStyledEditText(String.valueOf(pr.weekendPct), "10");
        edtWe.setInputType(InputType.TYPE_CLASS_NUMBER);
        card.addView(edtWe);

        AppCompatButton btnSave = act.createPrimaryButton("Lưu cấu hình giá");
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pr.enabled = swOn.isChecked();
                pr.peakFrom = parseSafe(peakEdts[0], 17);
                pr.peakTo = parseSafe(peakEdts[1], 21);
                pr.peakPct = parseSafe(peakEdts[2], 25);
                pr.offFrom = parseSafe(offEdts[0], 9);
                pr.offTo = parseSafe(offEdts[1], 15);
                pr.offPct = parseSafe(offEdts[2], 15);
                pr.weekendPct = parseSafe(edtWe, 10);

                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                        "Cấu hình giá theo khung giờ", pr.enabled ? "Đang bật" : "Đang tắt");
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã lưu cấu hình giá giờ",
                        new String[][]{
                                {"Trạng thái", pr.enabled ? "Đang bật" : "Đang tắt"},
                                {"Cao điểm", "+" + pr.peakPct + "%"}
                        }, "Hoàn tất", null);
            }
        });
        card.addView(btnSave);
        act.containerDynamicBody.addView(card);

        // Bảng xem trước giá (Sân 1)
        SanCauLong c0 = DataStore.listSan.get(0);
        String today = DataStore.getRealTodayIso();
        String monIso = DataStore.addDaysIso(today, -DataStore.getMondayDayIndex(today));
        String satIso = DataStore.addDaysIso(monIso, 5);

        act.containerDynamicBody.addView(act.createSectionHeading("Xem trước (" + c0.getTenSan() + ", giá gốc " + act.formatMoney(c0.getGiaMoiGio()) + ")"));
        LinearLayout prevCard = act.createCard();
        prevCard.addView(act.createKeyValueRow("Giờ vắng 10:00 (ngày thường)", act.formatMoney(DataStore.getHourPrice(c0, monIso, 10)) + "/giờ", false));
        prevCard.addView(act.createKeyValueRow("Giờ thường 07:00 (ngày thường)", act.formatMoney(DataStore.getHourPrice(c0, monIso, 7)) + "/giờ", false));
        prevCard.addView(act.createKeyValueRow("Cao điểm 18:00 (ngày thường)", act.formatMoney(DataStore.getHourPrice(c0, monIso, 18)) + "/giờ", false));
        prevCard.addView(act.createKeyValueRow("Cuối tuần 18:00 (Thứ Bảy)", act.formatMoney(DataStore.getHourPrice(c0, satIso, 18)) + "/giờ", true));
        if (!pr.enabled) {
            prevCard.addView(act.createMintNote("Đang tắt – mọi khung giờ hiện dùng giá gốc của sân."));
        }
        act.containerDynamicBody.addView(prevCard);
    }

    private EditText[] addThreeNumberInputs(LinearLayout parent, int v0, int v1, int v2) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int[] vals = {v0, v1, v2};
        EditText[] out = new EditText[3];
        for (int i = 0; i < 3; i++) {
            EditText e = act.createStyledEditText(String.valueOf(vals[i]), "");
            e.setInputType(InputType.TYPE_CLASS_NUMBER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) lp.rightMargin = act.dp(8);
            e.setLayoutParams(lp);
            row.addView(e);
            out[i] = e;
        }
        parent.addView(row);
        return out;
    }

    private int parseSafe(EditText edt, int fallback) {
        try {
            return Math.max(0, Integer.parseInt(edt.getText().toString().trim()));
        } catch (Exception e) {
            return fallback;
        }
    }

    private void renderPromotionsSubTab() {
        for (final DataStore.VoucherItem v : DataStore.listVouchers) {
            LinearLayout card = act.createCard();
            LinearLayout top = act.createHorizontalRow();

            TextView tvCode = new TextView(act);
            tvCode.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvCode.setText("🎟️ " + v.code);
            tvCode.setTextColor(act.colInk());
            tvCode.setTextSize(15.5f);
            tvCode.setTypeface(null, Typeface.BOLD);
            top.addView(tvCode);

            Switch sw = new Switch(act);
            sw.setChecked(v.active);
            sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    v.active = isChecked;
                    act.sqlHelper.saveVoucherAsync(v.code, v.pct, v.desc, v.fromHour, v.toHour, v.active);
                    DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                            "Bật/tắt mã khuyến mãi", v.code + " → " + (isChecked ? "Bật" : "Tắt"));
                }
            });
            top.addView(sw);
            card.addView(top);

            TextView tvDesc = new TextView(act);
            tvDesc.setText(v.desc + " • đã dùng " + v.usedCount + " lần");
            tvDesc.setTextColor(act.colMut());
            tvDesc.setPadding(0, act.dp(4), 0, 0);
            card.addView(tvDesc);
            act.containerDynamicBody.addView(card);
        }

        AppCompatButton btnNewVc = act.createPrimaryButton("+ Tạo mã khuyến mãi");
        btnNewVc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreateVoucherModal();
            }
        });
        act.containerDynamicBody.addView(btnNewVc);

        act.containerDynamicBody.addView(act.createSectionHeading("Quyền lợi hạng VIP"));
        LinearLayout vipCard = act.createCard();
        for (DataStore.VipTier t : DataStore.VIP_TIERS) {
            vipCard.addView(act.createKeyValueRow(
                    "👑 " + t.name + " (≥ " + t.minPoints + " điểm)",
                    "Giảm " + t.discountPct + "% tiền sân", false));
        }
        vipCard.addView(act.createMintNote("Mỗi giờ chơi hoàn thành được tích lũy +10 điểm VIP."));
        act.containerDynamicBody.addView(vipCard);
    }

    private void showCreateVoucherModal() {
        LinearLayout root = act.createModalRoot("Tạo mã khuyến mãi mới");
        root.addView(act.createFieldLabel("Mã khuyến mãi"));
        final EditText edtCode = act.createStyledEditText("", "VD: GIOVANG30");
        root.addView(edtCode);

        root.addView(act.createFieldLabel("Mức giảm (%)"));
        final EditText edtPct = act.createStyledEditText("10", "10");
        edtPct.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(edtPct);

        root.addView(act.createFieldLabel("Giới hạn khung giờ áp dụng (bỏ trống = cả ngày)"));
        LinearLayout hrRow = new LinearLayout(act);
        hrRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText edtFrom = act.createStyledEditText("", "Từ giờ (VD: 9)");
        edtFrom.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = act.dp(8);
        edtFrom.setLayoutParams(l1);

        final EditText edtTo = act.createStyledEditText("", "Đến giờ (VD: 15)");
        edtTo.setInputType(InputType.TYPE_CLASS_NUMBER);
        edtTo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hrRow.addView(edtFrom);
        hrRow.addView(edtTo);
        root.addView(hrRow);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnCreate = act.createPrimaryButton("Tạo mã");
        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String c = edtCode.getText().toString().trim().toUpperCase(Locale.US);
                if (c.isEmpty()) {
                    UiPopupHelper.showWarning(act, "Thiếu mã khuyến mãi", "Vui lòng nhập mã code.");
                    return;
                }
                for (DataStore.VoucherItem ex : DataStore.listVouchers) {
                    if (ex.code.equalsIgnoreCase(c)) {
                        UiPopupHelper.showError(act, "Mã đã tồn tại", "Mã " + c + " đã có trong hệ thống.");
                        return;
                    }
                }
                int pct = Math.min(90, Math.max(1, parseSafe(edtPct, 10)));
                Integer fh = null, th = null;
                String fs = edtFrom.getText().toString().trim();
                String ts = edtTo.getText().toString().trim();
                if (!fs.isEmpty() && !ts.isEmpty()) {
                    try {
                        fh = Integer.parseInt(fs);
                        th = Integer.parseInt(ts);
                    } catch (Exception ignored) {}
                }
                String desc = "Giảm " + pct + "%" + (fh != null && th != null ? (" khung " + fh + "–" + th + "h") : " tiền sân");
                DataStore.listVouchers.add(new DataStore.VoucherItem(c, pct, desc, fh, th, true));
                act.sqlHelper.saveVoucherAsync(c, pct, desc, fh, th, true);
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân", "Tạo mã khuyến mãi", c + " (-" + pct + "%)");
                dlg.dismiss();
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã tạo mã khuyến mãi",
                        new String[][]{{"Mã code", c}, {"Ưu đãi", desc}}, "Hoàn tất", null);
            }
        });
        root.addView(btnCreate);

        AppCompatButton btnCancel = act.createOutlineButton("Hủy");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }

    // ==================== TAB 3 ADMIN: KHO DỊCH VỤ ====================

    public void renderAdminInventoryTab() {
        act.setHeaderContent("Kho dịch vụ", "Tồn kho trừ tự động khi nhân viên giao đồ", null);

        for (final DichVuKho item : DataStore.listDichVu) {
            LinearLayout card = act.createCard();
            LinearLayout top = act.createHorizontalRow();
            top.addView(act.createProductThumbView(item, 52));

            LinearLayout info = new LinearLayout(act);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvN = new TextView(act);
            tvN.setText(item.getBieuTuong() + " " + item.getTenMon());
            tvN.setTextColor(act.colInk());
            tvN.setTextSize(15f);
            tvN.setTypeface(null, Typeface.BOLD);
            info.addView(tvN);

            boolean low = item.getSoLuongTon() < 20;
            TextView pill = act.createStatusPill(
                    "Tồn " + item.getSoLuongTon() + (low ? " • sắp hết" : ""),
                    low ? "DANG_CHOI" : "DA_COC");
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = act.dp(4);
            pill.setLayoutParams(plp);
            info.addView(pill);
            top.addView(info);
            card.addView(top);

            card.addView(act.createFieldLabel("Đơn giá bán (VNĐ)"));
            LinearLayout pRow = act.createHorizontalRow();
            final EditText edtP = act.createStyledEditText(String.valueOf(item.getDonGia()), "10000");
            edtP.setInputType(InputType.TYPE_CLASS_NUMBER);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            elp.rightMargin = act.dp(8);
            edtP.setLayoutParams(elp);
            pRow.addView(edtP);

            AppCompatButton btnSave = act.createSmallButton("Lưu giá");
            btnSave.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int np = parseSafe(edtP, item.getDonGia());
                    item.setDonGia(np);
                    act.sqlHelper.updateServiceAsync(item.getId(), np, item.getSoLuongTon());
                    DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                            "Đổi đơn giá món", item.getTenMon() + " → " + act.formatMoney(np));
                    UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã lưu đơn giá",
                            new String[][]{{"Mặt hàng", item.getTenMon()}, {"Đơn giá mới", act.formatMoney(np)}}, "Hoàn tất", null);
                }
            });
            pRow.addView(btnSave);
            card.addView(pRow);

            AppCompatButton btnRestock = act.createOutlineButton("+ Nhập thêm hàng");
            btnRestock.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showRestockItemModal(item);
                }
            });
            card.addView(btnRestock);
            act.containerDynamicBody.addView(card);
        }

        AppCompatButton btnAddNew = act.createPrimaryButton("+ Thêm mặt hàng mới");
        btnAddNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddNewServiceItemModal();
            }
        });
        act.containerDynamicBody.addView(btnAddNew);
    }

    private void showRestockItemModal(final DichVuKho item) {
        LinearLayout root = act.createModalRoot("Nhập thêm: " + item.getTenMon());
        root.addView(act.createFieldLabel("Số lượng nhập thêm"));
        final EditText edtQ = act.createStyledEditText("10", "10");
        edtQ.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(edtQ);

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnOk = act.createPrimaryButton("Xác nhận nhập kho");
        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int add = parseSafe(edtQ, 0);
                if (add <= 0) return;
                item.setSoLuongTon(item.getSoLuongTon() + add);
                if (item.getSoLuongTon() >= 20) item.setDaCanhBaoSapHet(false);
                act.sqlHelper.updateServiceAsync(item.getId(), item.getDonGia(), item.getSoLuongTon());
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân",
                        "Nhập kho", item.getTenMon() + " +" + add);
                dlg.dismiss();
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã nhập kho thành công",
                        new String[][]{
                                {"Mặt hàng", item.getTenMon()},
                                {"Số lượng nhập", "+" + add},
                                {"Tồn mới", item.getSoLuongTon() + " " + item.getDonVi()}
                        }, "Hoàn tất", null);
            }
        });
        root.addView(btnOk);

        AppCompatButton btnClose = act.createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAddNewServiceItemModal() {
        LinearLayout root = act.createModalRoot("Thêm mặt hàng mới");
        root.addView(act.createFieldLabel("Tên mặt hàng"));
        final EditText edtName = act.createStyledEditText("", "VD: Nước tăng lực Redbull");
        root.addView(edtName);

        root.addView(act.createFieldLabel("Đơn giá bán (VNĐ)"));
        final EditText edtPrice = act.createStyledEditText("15000", "15000");
        edtPrice.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(edtPrice);

        root.addView(act.createFieldLabel("Số lượng tồn ban đầu"));
        final EditText edtStock = act.createStyledEditText("25", "25");
        edtStock.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(edtStock);

        root.addView(act.createFieldLabel("Danh mục"));
        final int[] catIdx = {0};
        ArrayList<String> cats = new ArrayList<>(Arrays.asList("Đồ uống", "Phụ kiện cầu lông"));
        root.addView(act.createStyledSpinner(cats, 0, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                catIdx[0] = position;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        final AlertDialog dlg = act.createBottomModal(root);
        AppCompatButton btnAdd = act.createPrimaryButton("Thêm vào kho & Lưu SQL Server");
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = edtName.getText().toString().trim();
                if (n.isEmpty()) {
                    UiPopupHelper.showWarning(act, "Thiếu tên mặt hàng", "Vui lòng nhập tên món cần thêm.");
                    return;
                }
                int p = parseSafe(edtPrice, 15000);
                int q = parseSafe(edtStock, 20);
                String cat = (catIdx[0] == 0) ? "drink" : "gear";
                String icon = "drink".equals(cat) ? "🥤" : "🏸";
                String unit = "drink".equals(cat) ? "Chai" : "Cái";
                int newId = DataStore.listDichVu.size() + 1;

                DataStore.listDichVu.add(new DichVuKho(newId, n, p, unit, q, icon, cat, 0));
                act.sqlHelper.addServiceWithCategoryAsync(n, p, unit, q, cat);
                DataStore.addAuditLog(act.sqlHelper, act.currentUserName, "Chủ sân", "Thêm mặt hàng mới", n);
                dlg.dismiss();
                act.renderScreen();
                UiPopupHelper.showRows(act, UiPopupHelper.TYPE_SUCCESS, "Đã thêm mặt hàng",
                        new String[][]{{"Mặt hàng", n}, {"Tồn đầu", q + " " + unit}}, "Hoàn tất", null);
            }
        });
        root.addView(btnAdd);

        AppCompatButton btnCancel = act.createOutlineButton("Hủy");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }
}
