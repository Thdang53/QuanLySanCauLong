package com.example.androidapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.cardview.widget.CardView;

import com.bumptech.glide.Glide;
import com.example.androidapp.model.DataStore;
import com.example.androidapp.model.DichVuKho;
import com.example.androidapp.model.LichDatSan;
import com.example.androidapp.model.NhanVienUyTin;
import com.example.androidapp.model.SanCauLong;
import com.example.androidapp.model.SqlServerHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

public class DaviesArenaActivity extends AppCompatActivity {

    private final SqlServerHelper sqlHelper = new SqlServerHelper();
    private String currentRole = "CUSTOMER";
    private String currentUserName = "Nguyễn Minh Khang";
    private int currentTab = 0;

    // Booking form & Customer tabs state (Role Customer)
    private int selectedCourtId = 1;
    private String selectedDateStr = "15/11/2026";
    private int selectedFromHour = 18;
    private int selectedToHour = 20;
    private int customerBookingSubTab = 0; // 0 = Đang chơi, 1 = Sắp tới, 2 = Đã hoàn thành
    private int customerDrinkBookingId = 2; // Mặc định Sân 3 đang chơi
    private String customerDrinkCategory = "ALL"; // ALL, DRINK, EQUIP
    private final java.util.Map<Integer, Integer> customerCart = new java.util.HashMap<>();
    private final boolean[] customerDrinkNoteFlags = {false, true, false, false}; // Nhiều đá, Ướp lạnh, Giao gấp, Kiểm tra vợt
    private String customerDrinkCustomNote = "";
    private boolean customerDrinkPayByBill = true; // true = Cộng vào bill cuối giờ, false = VietQR ngay
    private String customerOverlayPage = "NONE"; // NONE, WEEK_SCHEDULE, INVOICES, NOTIFICATIONS
    private int customerSelectedWeekDayIdx = 3; // 0..6 (16 T2 .. 22 CN, mặc định 3 = 19 T5)
    private int customerSelectedInvoiceMonthIdx = 0; // 0 = Tháng 11, 1 = Tháng 10, 2 = Tháng 9

    // Staff reputation & shift schedule state (Hỗ trợ chọn bất kỳ ngày cụ thể nào bằng lịch DatePicker + chuyển tuần)
    private int selectedStaffIndex = 0;
    private int staffRepSubTab = 0; // 0 = Điểm uy tín, 1 = Lịch ca trực của tôi (đồng bộ với Admin)
    private int staffShiftYear = 2026;
    private int staffShiftMonth = 11;
    private int staffShiftWeekMondayDay = 16; // Thứ 2 đầu tuần đang xem (Mặc định tuần 16/11 - 22/11/2026)
    private int staffSelectedShiftDayIdx = 3; // 0..6 (T2..CN trong tuần đang chọn, mặc định 3 = Thứ 5)
    private boolean staffFilterOnlyMyShift = false; // false = Xem đủ 3 ca (Sáng/Chiều/Tối), true = Chỉ lọc ca của tôi
    private final java.util.Set<String> staffCheckedInShiftKeys = new java.util.HashSet<>(); // Lưu key "dd/MM/yyyy_slot"

    // Admin revenue date & filter state (Mặc định 15/11/2026, có đầy đủ dữ liệu từ 01/11/2026 -> 30/11/2026)
    private int adminSelectedDay = 15;
    private int adminChartEndDay = 15;
    private int adminSelectedMonth = 11;
    private int adminSelectedYear = 2026;
    private boolean pendingScrollToInvoices = false;
    private String adminInvoiceFilter = "ALL"; // ALL, COC_QR, TAI_QUAY, DICH_VU

    // Admin Nhân sự & Xếp ca state
    private int adminStaffSubTab = 0; // 0 = Xếp hạng & Đánh giá, 1 = Xếp ca nhân viên
    private int adminSelectedShiftDayIdx = 0; // 0..6 (T2..CN)

    // Header & Body Views
    private FrameLayout layoutHeaderCurved;
    private TextView tvHeaderTitle, tvHeaderSub, tvHeaderGlass, btnHeaderLogout, btnHeaderTheme;
    private LinearLayout containerDynamicBody;
    private ScrollView scrollMainContent;

    // Bottom Navigation Views (.u041)
    private FrameLayout navSlot0, navSlot1, navSlot2, navSlot3;
    private TextView navBubble0, navBubble1, navBubble2, navBubble3;
    private TextView navIcon0, navIcon1, navIcon2, navIcon3;
    private TextView navLabel0, navLabel1, navLabel2, navLabel3;
    private TextView navBadge1;

    // Live 1-second timer for playing courts (Mỗi sân có mốc thời gian Check-in độc lập)
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final ArrayList<TextView> activeTimerViews = new ArrayList<>();
    private final java.util.Map<TextView, Long> activeTimerStartMap = new java.util.HashMap<>();
    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            for (TextView tv : activeTimerViews) {
                if (tv != null) {
                    Long startMs = activeTimerStartMap.get(tv);
                    if (startMs == null || startMs <= 0L) startMs = DataStore.startTimeSan3;
                    long elapsedSec = Math.max(0, (now - startMs) / 1000L);
                    String formatted = String.format(Locale.getDefault(), "%02d:%02d:%02d",
                            elapsedSec / 3600, (elapsedSec / 60) % 60, elapsedSec % 60);
                    tv.setText(formatted);
                }
            }
            timerHandler.postDelayed(this, 1000);
        }
    };

    private void registerTimerView(TextView tv, int courtId) {
        long startMs = 0L;
        for (LichDatSan b : DataStore.listLichDat) {
            if (b.getMaSan() == courtId && "DANG_CHOI".equals(b.getTrangThai())) {
                startMs = b.getStartTimeMillis();
                break;
            }
        }
        if (startMs <= 0L) {
            startMs = (courtId == 3) ? DataStore.startTimeSan3 : System.currentTimeMillis();
        }
        long elapsedSec = Math.max(0, (System.currentTimeMillis() - startMs) / 1000L);
        tv.setText(String.format(Locale.getDefault(), "%02d:%02d:%02d",
                elapsedSec / 3600, (elapsedSec / 60) % 60, elapsedSec % 60));
        activeTimerViews.add(tv);
        activeTimerStartMap.put(tv, startMs);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_davies_arena);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Window window = getWindow();
            window.setStatusBarColor(Color.parseColor("#0D9488"));
            window.setNavigationBarColor(Color.parseColor("#EEF4F3"));
        }

        DataStore.initIfEmpty();

        // Đồng bộ toàn bộ mốc ngày/tháng/năm mặc định theo thời gian thực của hệ thống
        java.util.Calendar nowCal = java.util.Calendar.getInstance();
        int realDay = nowCal.get(java.util.Calendar.DAY_OF_MONTH);
        int realMonth = nowCal.get(java.util.Calendar.MONTH) + 1;
        int realYear = nowCal.get(java.util.Calendar.YEAR);
        selectedDateStr = DataStore.getRealTodayDateStr();
        adminSelectedDay = realDay;
        adminChartEndDay = Math.max(7, realDay);
        adminSelectedMonth = realMonth;
        adminSelectedYear = realYear;

        int dow = nowCal.get(java.util.Calendar.DAY_OF_WEEK);
        int mondayOffset = (dow == java.util.Calendar.SUNDAY) ? 6 : (dow - java.util.Calendar.MONDAY);
        staffSelectedShiftDayIdx = mondayOffset;
        adminSelectedShiftDayIdx = mondayOffset;
        java.util.Calendar monCal = (java.util.Calendar) nowCal.clone();
        monCal.add(java.util.Calendar.DAY_OF_MONTH, -mondayOffset);
        staffShiftYear = monCal.get(java.util.Calendar.YEAR);
        staffShiftMonth = monCal.get(java.util.Calendar.MONTH) + 1;
        staffShiftWeekMondayDay = monCal.get(java.util.Calendar.DAY_OF_MONTH);

        Intent intent = getIntent();
        if (intent != null) {
            String roleExtra = intent.getStringExtra("USER_ROLE");
            String nameExtra = intent.getStringExtra("USER_NAME");
            if (roleExtra != null) currentRole = roleExtra;
            currentTab = intent.getIntExtra("INITIAL_TAB", 0);
            customerBookingSubTab = intent.getIntExtra("INITIAL_SUBTAB", 0);
            String overlayExtra = intent.getStringExtra("INITIAL_OVERLAY");
            if (overlayExtra != null) customerOverlayPage = overlayExtra;
            if (nameExtra != null && !nameExtra.trim().isEmpty()) {
                if (nameExtra.contains("\uFFFD") || "Khách Hàng".equalsIgnoreCase(nameExtra.trim())) {
                    currentUserName = "Nguyễn Minh Khang";
                } else {
                    currentUserName = nameExtra.trim();
                }
            }
        }

        // Nếu đăng nhập là Nhân viên (hungnv / maitran / namle), tự động chọn đúng hồ sơ nhân viên đó
        if ("STAFF".equals(currentRole)) {
            for (int i = 0; i < DataStore.listNhanVien.size(); i++) {
                if (DataStore.listNhanVien.get(i).getHoTen().equalsIgnoreCase(currentUserName)) {
                    selectedStaffIndex = i;
                    break;
                }
            }
        }

        // Tìm sân trống đầu tiên làm mặc định cho Khách hàng
        for (SanCauLong s : DataStore.listSan) {
            if ("TRONG".equals(s.getTrangThai())) {
                selectedCourtId = s.getId();
                break;
            }
        }

        initViews();
        setupHeaderAndNavActions();
        renderScreen();
        timerHandler.post(timerRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        timerHandler.removeCallbacks(timerRunnable);
    }

    private void initViews() {
        scrollMainContent = findViewById(R.id.scrollMainContent);
        layoutHeaderCurved = findViewById(R.id.layoutHeaderCurved);
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        tvHeaderSub = findViewById(R.id.tvHeaderSub);
        tvHeaderGlass = findViewById(R.id.tvHeaderGlass);
        btnHeaderLogout = findViewById(R.id.btnHeaderLogout);
        btnHeaderTheme = findViewById(R.id.btnHeaderTheme);
        containerDynamicBody = findViewById(R.id.containerDynamicBody);

        navSlot0 = findViewById(R.id.navSlot0);
        navSlot1 = findViewById(R.id.navSlot1);
        navSlot2 = findViewById(R.id.navSlot2);
        navSlot3 = findViewById(R.id.navSlot3);

        navBubble0 = findViewById(R.id.navBubble0);
        navBubble1 = findViewById(R.id.navBubble1);
        navBubble2 = findViewById(R.id.navBubble2);
        navBubble3 = findViewById(R.id.navBubble3);

        navIcon0 = findViewById(R.id.navIcon0);
        navIcon1 = findViewById(R.id.navIcon1);
        navIcon2 = findViewById(R.id.navIcon2);
        navIcon3 = findViewById(R.id.navIcon3);

        navLabel0 = findViewById(R.id.navLabel0);
        navLabel1 = findViewById(R.id.navLabel1);
        navLabel2 = findViewById(R.id.navLabel2);
        navLabel3 = findViewById(R.id.navLabel3);

        navBadge1 = findViewById(R.id.navBadge1);
    }

    private void setupHeaderAndNavActions() {
        btnHeaderLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent back = new Intent(DaviesArenaActivity.this, LoginActivity.class);
                startActivity(back);
                finish();
            }
        });

        btnHeaderTheme.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ("STAFF".equals(currentRole)) {
                    showStaffBellNotificationModal();
                } else {
                    UiPopupHelper.showInfo(
                            DaviesArenaActivity.this,
                            "🌿",
                            "CHỦ ĐỀ GIAO DIỆN",
                            "Giao diện Emerald Davies Arena",
                            "Hệ thống đang sử dụng bộ nhận diện Emerald Mint (Xanh Ngọc Lục Bảo) đồng bộ cho cả 3 phân quyền: Khách hàng, Nhân viên và Chủ sân."
                    );
                }
            }
        });

        navSlot0.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerOverlayPage = "NONE";
                currentTab = 0;
                renderScreen();
                scrollMainContent.smoothScrollTo(0, 0);
            }
        });

        navSlot1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerOverlayPage = "NONE";
                currentTab = 1;
                renderScreen();
                scrollMainContent.smoothScrollTo(0, 0);
            }
        });

        navSlot2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerOverlayPage = "NONE";
                currentTab = 2;
                renderScreen();
                scrollMainContent.smoothScrollTo(0, 0);
            }
        });

        navSlot3.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerOverlayPage = "NONE";
                currentTab = 3;
                renderScreen();
                scrollMainContent.smoothScrollTo(0, 0);
            }
        });
    }

    private void setCurvedHeaderVisible(boolean visible) {
        if (layoutHeaderCurved == null || containerDynamicBody == null) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) containerDynamicBody.getLayoutParams();
        if (visible) {
            layoutHeaderCurved.setVisibility(View.VISIBLE);
            lp.topMargin = dp(-32);
        } else {
            layoutHeaderCurved.setVisibility(View.GONE);
            lp.topMargin = dp(8);
        }
        containerDynamicBody.setLayoutParams(lp);
    }

    // ==================== RENDER CHÍNH ĐỒNG BỘ 100% THEO ROLE & TAB ====================
    private void renderScreen() {
        setCurvedHeaderVisible(true);
        activeTimerViews.clear();
        activeTimerStartMap.clear();
        containerDynamicBody.removeAllViews();
        updateBottomNavForRole();

        if ("CUSTOMER".equals(currentRole)) {
            if (currentTab == 0) renderCustomerBookTab();
            else if (currentTab == 1) renderCustomerBookingsTab();
            else if (currentTab == 2) renderCustomerDrinkShopTab();
            else renderCustomerAccountTab();
        } else if ("STAFF".equals(currentRole)) {
            if (currentTab == 0) renderStaffCourtMapTab();
            else if (currentTab == 1) renderStaffApproveDepositTab();
            else if (currentTab == 2) renderStaffShiftScheduleTab();
            else renderStaffReputationTab();
        } else {
            if (currentTab == 0) renderAdminRevenueTab();
            else if (currentTab == 1) renderAdminLeaderboardTab();
            else if (currentTab == 2) renderAdminCourtsAndPriceTab();
            else renderAdminInventoryTab();
        }
    }

    private void updateBottomNavForRole() {
        String[] icons;
        String[] labels;
        if ("CUSTOMER".equals(currentRole)) {
            icons = new String[]{"⊞", "🏸", "🥤", "👤"};
            labels = new String[]{"Đặt sân", "Lịch của tôi", "Gọi nước", "Tài khoản"};
            navSlot3.setVisibility(View.VISIBLE);
        } else if ("STAFF".equals(currentRole)) {
            icons = new String[]{"⊞", "✓", "📅", "☆"};
            labels = new String[]{"Sơ đồ sân", "Duyệt cọc", "Ca trực", "Uy tín"};
            navSlot3.setVisibility(View.VISIBLE);
        } else {
            icons = new String[]{"📊", "🏆", "⚙️", "📦"};
            labels = new String[]{"Doanh thu", "Xếp hạng", "Sân & Giá", "Kho"};
            navSlot3.setVisibility(View.VISIBLE);
        }

        TextView[] bubbles = {navBubble0, navBubble1, navBubble2, navBubble3};
        TextView[] rawIcons = {navIcon0, navIcon1, navIcon2, navIcon3};
        TextView[] rawLabels = {navLabel0, navLabel1, navLabel2, navLabel3};

        for (int i = 0; i < icons.length; i++) {
            bubbles[i].setText(icons[i]);
            rawIcons[i].setText(icons[i]);
            rawLabels[i].setText(labels[i]);

            if (i == currentTab) {
                bubbles[i].setVisibility(View.VISIBLE);
                rawIcons[i].setVisibility(View.GONE);
                rawLabels[i].setVisibility(View.VISIBLE);
            } else {
                bubbles[i].setVisibility(View.GONE);
                rawIcons[i].setVisibility(View.VISIBLE);
                rawLabels[i].setVisibility(View.GONE);
            }
        }

        // Badge đỏ báo số đơn chờ duyệt cọc ở Tab Duyệt cọc + Chuông thông báo góc trên của Nhân viên
        int pendingCount = countPendingDeposits();
        if ("STAFF".equals(currentRole)) {
            int pendingDrinks = 0;
            int paidBillsCount = 0;
            for (DataStore.DonGoiDichVu d : DataStore.listDonDichVu) {
                if ("CHO_GIAO".equals(d.trangThai)) pendingDrinks++;
            }
            for (LichDatSan b : DataStore.listLichDat) {
                if ("HOAN_THANH".equals(b.getTrangThai()) || "DA_COC".equals(b.getTrangThai())) {
                    paidBillsCount++;
                }
            }
            int totalBellAlerts = pendingCount + pendingDrinks + paidBillsCount;
            ViewGroup.LayoutParams hLp = btnHeaderTheme.getLayoutParams();
            hLp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            btnHeaderTheme.setLayoutParams(hLp);
            btnHeaderTheme.setPadding(dp(10), 0, dp(10), 0);
            btnHeaderTheme.setText("🔔 " + totalBellAlerts);
            btnHeaderTheme.setTextColor(Color.WHITE);
            btnHeaderTheme.setTypeface(null, Typeface.BOLD);

            if (pendingCount > 0 && currentTab != 1) {
                navBadge1.setText(String.valueOf(pendingCount));
                navBadge1.setVisibility(View.VISIBLE);
            } else {
                navBadge1.setVisibility(View.GONE);
            }
        } else {
            ViewGroup.LayoutParams hLp = btnHeaderTheme.getLayoutParams();
            hLp.width = dp(40);
            btnHeaderTheme.setLayoutParams(hLp);
            btnHeaderTheme.setPadding(0, 0, 0, 0);
            btnHeaderTheme.setText("🌙");
            navBadge1.setVisibility(View.GONE);
        }
    }

    // ==================== ROLE 1: KHÁCH HÀNG ====================

    /**
     * Tab 0 Khách hàng: Chọn sân 2 cột + Khung chọn Ngày, Giờ Từ - Đến + Cọc 30% VietQR
     */
    private void renderCustomerBookTab() {
        tvHeaderTitle.setText("Bạn muốn chơi\nsân nào?");
        tvHeaderSub.setText("Davies Arena • Đặt sân nhanh, cọc 30% qua VietQR");
        tvHeaderGlass.setVisibility(View.GONE);

        // Nếu sân đang chọn không còn TRỐNG (do vừa chuyển bảo trì hoặc đã đặt), tự chọn sân TRỐNG đầu tiên
        SanCauLong currentSel = getCourtById(selectedCourtId);
        if (currentSel == null || !"TRONG".equals(currentSel.getTrangThai())) {
            for (SanCauLong s : DataStore.listSan) {
                if ("TRONG".equals(s.getTrangThai())) {
                    selectedCourtId = s.getId();
                    break;
                }
            }
        }

        // 1. Thẻ trắng chứa lưới 2 cột (6 sân cầu lông)
        LinearLayout gridCard = createWhiteCard();
        gridCard.addView(buildCourtGridView(true));
        containerDynamicBody.addView(gridCard);

        // 2. Thẻ trắng chọn Ngày chơi, Giờ Từ - Đến, Tính tiền cọc 30%
        LinearLayout formCard = createWhiteCard();

        formCard.addView(createFieldLabel("Ngày chơi"));
        final TextView tvDateInput = createInputBox(selectedDateStr + "   📅");
        tvDateInput.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DatePickerDialog dp = new DatePickerDialog(DaviesArenaActivity.this,
                        new DatePickerDialog.OnDateSetListener() {
                            @Override
                            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                                selectedDateStr = String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year);
                                renderScreen();
                            }
                        }, DataStore.getRealTodayYear(), DataStore.getRealTodayMonth() - 1, DataStore.getRealTodayDay());
                dp.show();
            }
        });
        formCard.addView(tvDateInput);

        // Hàng 2 cột: Từ (Spinner) - Đến (Spinner)
        LinearLayout rowTime = new LinearLayout(this);
        rowTime.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowTimeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowTimeLp.topMargin = dp(6);
        rowTime.setLayoutParams(rowTimeLp);

        LinearLayout colFrom = new LinearLayout(this);
        colFrom.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colFromLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colFromLp.rightMargin = dp(8);
        colFrom.setLayoutParams(colFromLp);
        colFrom.addView(createFieldLabel("Từ"));

        final ArrayList<Integer> fromHours = new ArrayList<>();
        ArrayList<String> fromLabels = new ArrayList<>();
        int fromSelIdx = 0;
        for (int h = 6; h <= 21; h++) {
            if (h == selectedFromHour) fromSelIdx = fromHours.size();
            fromHours.add(h);
            fromLabels.add(String.format(Locale.getDefault(), "%02d:00", h));
        }
        Spinner spFrom = createStyledSpinner(fromLabels, fromSelIdx, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int newFrom = fromHours.get(position);
                if (newFrom != selectedFromHour) {
                    selectedFromHour = newFrom;
                    if (selectedToHour <= selectedFromHour) {
                        selectedToHour = selectedFromHour + 2;
                        if (selectedToHour > 22) selectedToHour = 22;
                    }
                    renderScreen();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        colFrom.addView(spFrom);

        LinearLayout colTo = new LinearLayout(this);
        colTo.setOrientation(LinearLayout.VERTICAL);
        colTo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        colTo.addView(createFieldLabel("Đến"));

        final ArrayList<Integer> toHours = new ArrayList<>();
        ArrayList<String> toLabels = new ArrayList<>();
        int toSelIdx = 0;
        for (int h = selectedFromHour + 1; h <= 22; h++) {
            if (h == selectedToHour) toSelIdx = toHours.size();
            toHours.add(h);
            toLabels.add(String.format(Locale.getDefault(), "%02d:00", h));
        }
        Spinner spTo = createStyledSpinner(toLabels, toSelIdx, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int newTo = toHours.get(position);
                if (newTo != selectedToHour) {
                    selectedToHour = newTo;
                    renderScreen();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        colTo.addView(spTo);

        rowTime.addView(colFrom);
        rowTime.addView(colTo);
        formCard.addView(rowTime);

        SanCauLong selCourt = getCourtById(selectedCourtId);
        int hours = Math.max(1, selectedToHour - selectedFromHour);
        int fee = hours * selCourt.getGiaMoiGio();
        int dep = (int) (fee * 0.3);

        formCard.addView(createKeyValueRow("Sân đang chọn",
                String.format(Locale.getDefault(), "%s (%02d:00 - %02d:00 • %d giờ)",
                        selCourt.getTenSan(), selectedFromHour, selectedToHour, hours), false));
        formCard.addView(createKeyValueRow("Tiền sân tạm tính", formatMoney(fee), false));
        formCard.addView(createKeyValueRow("Tiền cọc giữ sân (30%)", formatMoney(dep), true));

        AppCompatButton btnBookPay = createPrimaryPillButton("Đặt sân & Thanh toán cọc 30%");
        btnBookPay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SanCauLong c = getCourtById(selectedCourtId);
                if (c == null || !"TRONG".equals(c.getTrangThai())) {
                    UiPopupHelper.showWarning(DaviesArenaActivity.this, "Sân không khả dụng", "Vui lòng chọn một sân đang ở trạng thái TRỐNG!");
                    return;
                }
                if (hasBookingConflict(selectedCourtId, selectedDateStr, selectedFromHour, selectedToHour)) {
                    UiPopupHelper.showWarningWithIcon(
                            DaviesArenaActivity.this,
                            "⚠️",
                            "TRÙNG KHUNG GIỜ ĐẶT SÂN",
                            c.getTenSan() + " đã có lịch trong khung giờ này!",
                            "Bạn hoặc khách hàng khác đã tạo đơn đặt " + c.getTenSan() + " trong khung giờ giao với "
                                    + String.format(Locale.getDefault(), "%02d:00 - %02d:00", selectedFromHour, selectedToHour)
                                    + " ngày " + selectedDateStr + ".\nVui lòng chọn khung giờ khác hoặc chọn sân trống khác."
                    );
                    return;
                }
                showCustomerVietQrModal();
            }
        });
        formCard.addView(btnBookPay);

        containerDynamicBody.addView(formCard);
    }

    private boolean hasBookingConflict(int courtId, String dateStr, int fromH, int toH) {
        String prefix = String.format(Locale.getDefault(), "%s • %02d:00 - %02d:00", dateStr, fromH, toH);
        for (LichDatSan b : DataStore.listLichDat) {
            if (b.getMaSan() != courtId) continue;
            String st = b.getTrangThai();
            if ("DA_HUY".equals(st) || "HOAN_THANH".equals(st)) continue;
            if (b.getKhungGio() != null && (b.getKhungGio().startsWith(prefix)
                    || (b.getKhungGio().contains(dateStr) && b.getGioMoc().equals(String.format(Locale.getDefault(), "%02d:00", fromH))))) {
                return true;
            }
        }
        return false;
    }

    private String getShiftStaffForHour(int hour) {
        DataStore.initIfEmpty();
        if (DataStore.listLichPhanCa.isEmpty()) return "Nguyễn Văn Hùng";
        DataStore.ShiftDaySchedule todayShift = DataStore.listLichPhanCa.get(6); // CN (15/11/2026)
        if (hour < 12) return todayShift.nvCaSang;
        if (hour < 17) return todayShift.nvCaChieu;
        return todayShift.nvCaToi;
    }

    /**
     * Popup Quét VietQR để cọc 30%
     */
    private void showCustomerVietQrModal() {
        final SanCauLong c = getCourtById(selectedCourtId);
        final int hours = Math.max(1, selectedToHour - selectedFromHour);
        final int fee = hours * c.getGiaMoiGio();
        final int dep = (int) (fee * 0.3);

        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Quét VietQR để cọc"));

        ImageView ivQr = new ImageView(this);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(186), dp(186));
        qrLp.gravity = Gravity.CENTER_HORIZONTAL;
        qrLp.topMargin = dp(8);
        ivQr.setLayoutParams(qrLp);
        ivQr.setBackgroundResource(R.drawable.bg_input_field_14);
        ivQr.setPadding(dp(8), dp(8), dp(8), dp(8));
        ivQr.setImageResource(R.drawable.ic_vietqr_sample);

        String qrUrl = "https://img.vietqr.io/image/VCB-0901234567-compact2.png?amount=" + dep + "&addInfo=COC%20SAN%20" + c.getId();
        Glide.with(this)
                .load(qrUrl)
                .placeholder(R.drawable.ic_vietqr_sample)
                .error(R.drawable.ic_vietqr_sample)
                .into(ivQr);
        root.addView(ivQr);

        TextView tvBankBadge = createStatusPill("VietQR • Vietcombank", "DA_COC");
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.CENTER_HORIZONTAL;
        badgeLp.topMargin = dp(8);
        badgeLp.bottomMargin = dp(10);
        tvBankBadge.setLayoutParams(badgeLp);
        root.addView(tvBankBadge);

        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackgroundResource(R.drawable.bg_note_mint);
        infoBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        infoBox.addView(createKeyValueRow("Số tiền cọc (30%)", formatMoney(dep), true));
        infoBox.addView(createKeyValueRow("Nội dung CK", "COC SAN " + c.getId() + " " + DataStore.currentCustomerPhone, false));
        infoBox.addView(createKeyValueRow("Sân / Khung giờ",
                String.format(Locale.getDefault(), "%s • %s (%02d-%02dh)", c.getTenSan(), selectedDateStr, selectedFromHour, selectedToHour), false));
        root.addView(infoBox);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnPaid = createPrimaryPillButton("Tôi đã chuyển khoản cọc");
        btnPaid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String gioMoc = String.format(Locale.getDefault(), "%02d:00", selectedFromHour);
                String khung = String.format(Locale.getDefault(), "%s • %02d:00 - %02d:00 (%d giờ)",
                        selectedDateStr, selectedFromHour, selectedToHour, hours);
                String assignedStaff = getShiftStaffForHour(selectedFromHour);
                LichDatSan b = new LichDatSan(
                        DataStore.nextId(), c.getId(), c.getTenSan(),
                        currentUserName, DataStore.currentCustomerPhone, gioMoc, khung,
                        fee, dep, 0, "CHO_DUYET", assignedStaff, false
                );
                DataStore.listLichDat.add(0, b);
                dlg.dismiss();
                currentTab = 1;
                customerBookingSubTab = 1; // Nhảy thẳng sang mục "Sắp tới" để khách thấy đơn vừa đặt
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "💳",
                        "ĐẶT SÂN & GỬI CỌC 30%",
                        "Đã tạo đơn đặt sân thành công!",
                        "Đơn đặt " + c.getTenSan() + " (" + khung + ") với tiền cọc " + formatMoney(dep)
                                + " đã chuyển sang mục [Sắp tới] và gửi tới nhân viên trực ca (" + assignedStaff + ")."
                );
            }
        });
        root.addView(btnPaid);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);

        dlg.show();
    }

    /**
     * Tab 1 Khách hàng: Lịch của tôi -> Tách biệt rõ 3 tab con:
     * [🔴 Đang chơi] | [🟡 Sắp tới] | [✅ Hoàn thành] (Không gộp chung lộn xộn)
     */
    private void renderCustomerBookingsTab() {
        ArrayList<LichDatSan> playingList = new ArrayList<>();
        ArrayList<LichDatSan> upcomingList = new ArrayList<>();
        ArrayList<LichDatSan> historyList = new ArrayList<>();

        for (LichDatSan b : DataStore.listLichDat) {
            if ("DANG_CHOI".equals(b.getTrangThai())) {
                playingList.add(b);
            } else if ("CHO_DUYET".equals(b.getTrangThai()) || "DA_COC".equals(b.getTrangThai())) {
                upcomingList.add(b);
            } else {
                historyList.add(b);
            }
        }

        tvHeaderTitle.setText(customerBookingSubTab == 0 ? "Sân đang chơi"
                : (customerBookingSubTab == 1 ? "Lịch đặt sắp tới" : "Lịch sử hoàn thành"));
        tvHeaderSub.setText(customerBookingSubTab == 0
                ? "Theo dõi giờ chơi, hóa đơn tạm tính & nước đã gọi"
                : (customerBookingSubTab == 1 ? "Theo dõi trạng thái duyệt cọc 30% & nhận sân"
                : "Xem phiếu thu chi tiết & đánh giá nhân viên"));
        tvHeaderGlass.setVisibility(View.GONE);

        // Thanh chuyển đổi 3 tab con gọn gàng: [🔴 Đang chơi (X)] | [🟡 Sắp tới (X)] | [✅ Hoàn thành (X)]
        LinearLayout subTabCard = createWhiteCard();
        subTabCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout subTabRow = new LinearLayout(this);
        subTabRow.setOrientation(LinearLayout.HORIZONTAL);

        subTabRow.addView(createQuickFilterChip(
                "🔴 Đang chơi (" + playingList.size() + ")",
                customerBookingSubTab == 0, true, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerBookingSubTab = 0;
                        renderScreen();
                    }
                }));
        subTabRow.addView(createQuickFilterChip(
                "🟡 Sắp tới (" + upcomingList.size() + ")",
                customerBookingSubTab == 1, true, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerBookingSubTab = 1;
                        renderScreen();
                    }
                }));
        subTabRow.addView(createQuickFilterChip(
                "✅ Hoàn thành (" + historyList.size() + ")",
                customerBookingSubTab == 2, false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerBookingSubTab = 2;
                        renderScreen();
                    }
                }));
        subTabCard.addView(subTabRow);
        containerDynamicBody.addView(subTabCard);

        // ==================== SUB-TAB 0: SÂN ĐANG CHƠI (LIVE DASHBOARD) ====================
        if (customerBookingSubTab == 0) {
            if (playingList.isEmpty()) {
                LinearLayout empty = createWhiteCard();
                empty.addView(createMintNote("Hiện bạn chưa có sân nào đang mở tính giờ. Khi nhân viên Check-in mở sân, đồng hồ và bảng gọi nước trực tiếp sẽ hiển thị tại đây."));
                AppCompatButton btnGoUpcoming = createOutlinePillButton("Xem lịch đặt sắp tới (" + upcomingList.size() + ")");
                btnGoUpcoming.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerBookingSubTab = 1;
                        renderScreen();
                    }
                });
                empty.addView(btnGoUpcoming);
                containerDynamicBody.addView(empty);
                return;
            }

            for (final LichDatSan b : playingList) {
                LinearLayout card = createWhiteCard();

                // Header sân đang chơi + Đồng hồ live
                LinearLayout topRow = new LinearLayout(this);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvSan = new TextView(this);
                tvSan.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                tvSan.setText("🏸 " + b.getTenSan());
                tvSan.setTextColor(Color.parseColor("#1F2937"));
                tvSan.setTextSize(17f);
                tvSan.setTypeface(null, Typeface.BOLD);
                topRow.addView(tvSan);
                topRow.addView(createStatusPill("🔴 Đang chơi", "DANG_CHOI"));
                card.addView(topRow);

                // Khung đồng hồ đếm giờ thực tế gọn gàng
                LinearLayout liveBox = new LinearLayout(this);
                liveBox.setOrientation(LinearLayout.HORIZONTAL);
                liveBox.setGravity(Gravity.CENTER_VERTICAL);
                liveBox.setBackgroundResource(R.drawable.bg_badge_bad);
                liveBox.setPadding(dp(14), dp(10), dp(14), dp(10));
                LinearLayout.LayoutParams liveLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                liveLp.topMargin = dp(8);
                liveLp.bottomMargin = dp(8);
                liveBox.setLayoutParams(liveLp);

                LinearLayout liveLeft = new LinearLayout(this);
                liveLeft.setOrientation(LinearLayout.VERTICAL);
                liveLeft.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvSlotInfo = new TextView(this);
                tvSlotInfo.setText("🕒 " + b.getKhungGio());
                tvSlotInfo.setTextColor(Color.parseColor("#991B1B"));
                tvSlotInfo.setTextSize(12.2f);
                tvSlotInfo.setTypeface(null, Typeface.BOLD);
                liveLeft.addView(tvSlotInfo);

                TextView tvStaffDuty = new TextView(this);
                tvStaffDuty.setText("🧑‍💼 Trực ca: " + b.getNhanVienThu());
                tvStaffDuty.setTextColor(Color.parseColor("#7F1D1D"));
                tvStaffDuty.setTextSize(11.8f);
                liveLeft.addView(tvStaffDuty);
                liveBox.addView(liveLeft);

                TextView tvLiveTimer = new TextView(this);
                tvLiveTimer.setTextColor(Color.parseColor("#DC2626"));
                tvLiveTimer.setTextSize(21f);
                tvLiveTimer.setTypeface(null, Typeface.BOLD);
                registerTimerView(tvLiveTimer, b.getMaSan());
                liveBox.addView(tvLiveTimer);
                card.addView(liveBox);

                // Khối tạm tính tiền tại sân (đã trừ cả phần nước thanh toán qua VietQR nếu có)
                int remain = Math.max(0, b.getTienSan() + b.getTienDichVu() - b.getTienCoc30() - b.getTienDichVuDaTraQR());
                LinearLayout billBox = new LinearLayout(this);
                billBox.setOrientation(LinearLayout.VERTICAL);
                billBox.setBackgroundResource(R.drawable.bg_input_field_14);
                billBox.setPadding(dp(12), dp(8), dp(12), dp(8));
                billBox.addView(createKeyValueRow("Tiền thuê sân (2 giờ)", formatMoney(b.getTienSan()), false));
                billBox.addView(createKeyValueRow("Tiền nước & phụ kiện tại sân", formatMoney(b.getTienDichVu()), false));
                billBox.addView(createKeyValueRow("Khấu trừ cọc 30% VietQR", "-" + formatMoney(b.getTienCoc30()), false));
                if (b.getTienDichVuDaTraQR() > 0) {
                    billBox.addView(createKeyValueRow("Nước đã trả qua VietQR", "-" + formatMoney(b.getTienDichVuDaTraQR()), false));
                }
                billBox.addView(createKeyValueRow("TẠM TÍNH TRẢ CUỐI GIỜ", formatMoney(remain), true));
                card.addView(billBox);

                // Danh sách các lượt gọi nước trong ca của sân này
                ArrayList<DataStore.DonGoiDichVu> courtOrders = getServiceOrdersForBooking(b.getId(), b.getMaSan());
                if (!courtOrders.isEmpty()) {
                    card.addView(createFieldLabel("Nước & phụ kiện đã gọi (" + courtOrders.size() + " lượt)"));
                    for (final DataStore.DonGoiDichVu ord : courtOrders) {
                        card.addView(buildCompactServiceOrderRow(ord, b, false));
                    }
                }

                // Nút chuyển sang Tab Gọi Nước chuyên biệt cho đúng sân này
                AppCompatButton btnGoDrinkTab = createPrimaryPillButton("🥤 Gọi thêm nước uống / cầu lông / vợt");
                btnGoDrinkTab.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerDrinkBookingId = b.getId();
                        currentTab = 2; // Chuyển thẳng qua Tab 2 (Gọi nước)
                        renderScreen();
                        scrollMainContent.smoothScrollTo(0, 0);
                    }
                });
                card.addView(btnGoDrinkTab);

                containerDynamicBody.addView(card);
            }
            return;
        }

        // ==================== SUB-TAB 1: LỊCH SẮP TỚI (CHỜ DUYỆT CỌC & ĐÃ CỌC) ====================
        if (customerBookingSubTab == 1) {
            if (upcomingList.isEmpty()) {
                LinearLayout empty = createWhiteCard();
                empty.addView(createMintNote("Bạn chưa có lịch đặt sân nào sắp tới. Hãy chọn sân trống ở tab [Đặt sân] để giữ sân trước!"));
                AppCompatButton btnBookNew = createPrimaryPillButton("+ Đặt sân mới ngay");
                btnBookNew.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        currentTab = 0;
                        renderScreen();
                    }
                });
                empty.addView(btnBookNew);
                containerDynamicBody.addView(empty);
                return;
            }

            for (final LichDatSan b : upcomingList) {
                LinearLayout card = createWhiteCard();

                LinearLayout topRow = new LinearLayout(this);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvSan = new TextView(this);
                tvSan.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                tvSan.setText("📅 " + b.getTenSan());
                tvSan.setTextColor(Color.parseColor("#1F2937"));
                tvSan.setTextSize(16.5f);
                tvSan.setTypeface(null, Typeface.BOLD);
                topRow.addView(tvSan);
                topRow.addView(createStatusPill(getBookingStatusLabel(b.getTrangThai()), b.getTrangThai()));
                card.addView(topRow);

                TextView tvTime = new TextView(this);
                tvTime.setText("🕒 " + b.getKhungGio() + "\n🧑‍💼 Trực ca: " + b.getNhanVienThu());
                tvTime.setTextColor(Color.parseColor("#4B5563"));
                tvTime.setTextSize(12.3f);
                tvTime.setLineSpacing(dp(2), 1.0f);
                tvTime.setPadding(0, dp(4), 0, dp(6));
                card.addView(tvTime);

                int remain = Math.max(0, b.getTienSan() + b.getTienDichVu() - b.getTienCoc30() - b.getTienDichVuDaTraQR());
                LinearLayout moneyBox = new LinearLayout(this);
                moneyBox.setOrientation(LinearLayout.VERTICAL);
                moneyBox.setBackgroundResource(R.drawable.bg_input_field_14);
                moneyBox.setPadding(dp(12), dp(8), dp(12), dp(8));
                moneyBox.addView(createKeyValueRow("Tổng tiền sân", formatMoney(b.getTienSan()), false));
                moneyBox.addView(createKeyValueRow("Tiền cọc 30% (VietQR)", formatMoney(b.getTienCoc30()), false));
                if (b.getTienDichVu() > 0) {
                    moneyBox.addView(createKeyValueRow("Nước & cầu đặt trước", formatMoney(b.getTienDichVu()), false));
                }
                if (b.getTienDichVuDaTraQR() > 0) {
                    moneyBox.addView(createKeyValueRow("Nước đã trả qua VietQR", "-" + formatMoney(b.getTienDichVuDaTraQR()), false));
                }
                if (b.getChiTietDichVu() != null && !b.getChiTietDichVu().trim().isEmpty()) {
                    moneyBox.addView(createKeyValueRow("Món đặt trước", b.getChiTietDichVu(), false));
                }
                moneyBox.addView(createKeyValueRow("Còn lại trả khi Check-out", formatMoney(remain), true));
                card.addView(moneyBox);

                // Nếu đơn đang CHO_DUYET (quầy chưa xác nhận cọc) -> chỉ cho xem lại mã QR cọc hoặc Hủy yêu cầu (chưa cho gọi nước)
                LinearLayout actionRow = new LinearLayout(this);
                actionRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                actLp.topMargin = dp(8);
                actionRow.setLayoutParams(actLp);

                if ("CHO_DUYET".equals(b.getTrangThai())) {
                    AppCompatButton btnViewQr = createOutlinePillButton("📲 Xem mã QR cọc");
                    LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, dp(42), 1.15f);
                    b1Lp.rightMargin = dp(8);
                    btnViewQr.setLayoutParams(b1Lp);
                    btnViewQr.setTextSize(12.5f);
                    btnViewQr.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showCustomerDepositQrPreviewModal(b);
                        }
                    });
                    actionRow.addView(btnViewQr);
                } else {
                    AppCompatButton btnPreDrink = createPrimaryPillButton("🥤 Chuẩn bị nước/cầu");
                    LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, dp(42), 1.15f);
                    b1Lp.rightMargin = dp(8);
                    btnPreDrink.setLayoutParams(b1Lp);
                    btnPreDrink.setTextSize(12.5f);
                    btnPreDrink.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            customerDrinkBookingId = b.getId();
                            currentTab = 2;
                            renderScreen();
                        }
                    });
                    actionRow.addView(btnPreDrink);
                }

                AppCompatButton btnCancel = createOutlinePillButton("Hủy lịch");
                LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, dp(42), 0.85f);
                btnCancel.setLayoutParams(b2Lp);
                btnCancel.setTextSize(12.5f);
                btnCancel.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCustomerCancelConfirmModal(b);
                    }
                });
                actionRow.addView(btnCancel);
                card.addView(actionRow);

                containerDynamicBody.addView(card);
            }
            return;
        }

        // ==================== SUB-TAB 2: ĐÃ HOÀN THÀNH & LỊCH SỬ (TÁCH RIÊNG 100%) ====================
        if (historyList.isEmpty()) {
            LinearLayout empty = createWhiteCard();
            empty.addView(createMintNote("Chưa có lịch sử đơn hoàn thành hoặc đã hủy."));
            containerDynamicBody.addView(empty);
            return;
        }

        for (final LichDatSan b : historyList) {
            LinearLayout card = createWhiteCard();

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvSan = new TextView(this);
            tvSan.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvSan.setText(("HOAN_THANH".equals(b.getTrangThai()) ? "✅ " : "⚪ ") + b.getTenSan());
            tvSan.setTextColor(Color.parseColor("#1F2937"));
            tvSan.setTextSize(16.5f);
            tvSan.setTypeface(null, Typeface.BOLD);
            topRow.addView(tvSan);
            topRow.addView(createStatusPill(getBookingStatusLabel(b.getTrangThai()), b.getTrangThai()));
            card.addView(topRow);

            TextView tvTime = new TextView(this);
            tvTime.setText("🕒 " + b.getKhungGio() + "\n🧑‍💼 Thu ngân: " + b.getNhanVienThu());
            tvTime.setTextColor(Color.parseColor("#4B5563"));
            tvTime.setTextSize(12.3f);
            tvTime.setLineSpacing(dp(2), 1.0f);
            tvTime.setPadding(0, dp(4), 0, dp(6));
            card.addView(tvTime);

            if ("HOAN_THANH".equals(b.getTrangThai())) {
                int totalBill = b.getTienSan() + b.getTienDichVu();
                LinearLayout summaryBox = new LinearLayout(this);
                summaryBox.setOrientation(LinearLayout.VERTICAL);
                summaryBox.setBackgroundResource(R.drawable.bg_input_field_14);
                summaryBox.setPadding(dp(12), dp(8), dp(12), dp(8));
                summaryBox.addView(createKeyValueRow("Tiền sân (Đã gồm cọc 30%)", formatMoney(b.getTienSan()), false));
                summaryBox.addView(createKeyValueRow("Tiền nước & phụ kiện", formatMoney(b.getTienDichVu()), false));
                if (b.getChiTietDichVu() != null && !b.getChiTietDichVu().trim().isEmpty()) {
                    summaryBox.addView(createKeyValueRow("Chi tiết món", b.getChiTietDichVu(), false));
                }
                summaryBox.addView(createKeyValueRow("TỔNG ĐÃ THANH TOÁN", formatMoney(totalBill), true));
                card.addView(summaryBox);

                LinearLayout btnRow = new LinearLayout(this);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.topMargin = dp(8);
                btnRow.setLayoutParams(rowLp);

                AppCompatButton btnReceipt = createOutlinePillButton("🧾 Phiếu thu");
                LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(0, dp(42), 0.9f);
                r1Lp.rightMargin = dp(8);
                btnReceipt.setLayoutParams(r1Lp);
                btnReceipt.setTextSize(12.5f);
                btnReceipt.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCustomerCompletedReceiptModal(b);
                    }
                });
                btnRow.addView(btnReceipt);

                if (!b.isDaDanhGia()) {
                    AppCompatButton btnRate = createAmberPillButton("⭐ Chấm sao NV");
                    btnRate.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1.1f));
                    btnRate.setTextSize(12.5f);
                    btnRate.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showCustomerRateStaffModal(b);
                        }
                    });
                    btnRow.addView(btnRate);
                } else {
                    AppCompatButton btnRated = createPrimaryPillButton("✓ Đã đánh giá");
                    btnRated.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1.1f));
                    btnRated.setTextSize(12.5f);
                    btnRated.setEnabled(false);
                    btnRated.setAlpha(0.75f);
                    btnRow.addView(btnRated);
                }
                card.addView(btnRow);
            } else {
                card.addView(createMintNote("Đơn đặt sân này đã hủy và hoàn lại 100% tiền cọc " + formatMoney(b.getTienCoc30()) + "."));
                AppCompatButton btnRebook = createOutlinePillButton("🔄 Đặt lại " + b.getTenSan());
                btnRebook.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectedCourtId = b.getMaSan();
                        currentTab = 0;
                        renderScreen();
                    }
                });
                card.addView(btnRebook);
            }

            containerDynamicBody.addView(card);
        }
    }

    private void showCustomerCancelConfirmModal(final LichDatSan b) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Xác nhận hủy lịch đặt sân"));
        root.addView(createMintNote("Bạn đang yêu cầu hủy lịch đặt " + b.getTenSan() + " (" + b.getKhungGio() + ").\n"
                + "• Thời điểm hủy: Trước giờ chơi ≥ 2 tiếng\n"
                + "• Tiền cọc được hoàn: " + formatMoney(b.getTienCoc30()) + " (100%)"));

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
        AppCompatButton btnConfirm = createRedPillButton("Xác nhận hủy & Nhận hoàn cọc");
        btnConfirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean wasApprovedDeposit = "DA_COC".equals(b.getTrangThai());
                b.setTrangThai("DA_HUY");
                SanCauLong s = getCourtById(b.getMaSan());
                if (s != null && "DA_DAT".equals(s.getTrangThai())) {
                    s.setTrangThai("TRONG");
                    sqlHelper.updateCourtAsync(s.getId(), s.getGiaMoiGio(), "TRONG");
                }
                if (wasApprovedDeposit) {
                    DataStore.doanhThuCocQR = Math.max(0, DataStore.doanhThuCocQR - b.getTienCoc30());
                    ArrayList<DataStore.HoaDonChiTiet> listHd = DataStore.getTodayRevenueRecord().danhSachHoaDon;
                    for (int i = listHd.size() - 1; i >= 0; i--) {
                        DataStore.HoaDonChiTiet hd = listHd.get(i);
                        if ("DA_COC".equals(hd.trangThai) && hd.tenSan.equals(b.getTenSan())) {
                            listHd.remove(i);
                            break;
                        }
                    }
                }
                dlg.dismiss();
                customerBookingSubTab = 2; // Chuyển sang tab Hoàn thành/Lịch sử
                renderScreen();
                UiPopupHelper.showWarningWithIcon(
                        DaviesArenaActivity.this,
                        "🔄",
                        "HỦY LỊCH & HOÀN CỌC",
                        "Đã hủy lịch đặt sân!",
                        "Lịch đặt " + b.getTenSan() + " đã chuyển sang mục [Hoàn thành/Lịch sử] và hoàn trả 100% cọc " + formatMoney(b.getTienCoc30()) + "."
                );
            }
        });
        root.addView(btnConfirm);

        AppCompatButton btnBack = createOutlinePillButton("Giữ lại lịch đặt");
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnBack);
        dlg.show();
    }

    private void showCustomerDepositQrPreviewModal(final LichDatSan b) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Mã VietQR cọc • " + b.getTenSan()));

        ImageView ivQr = new ImageView(this);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(186), dp(186));
        qrLp.gravity = Gravity.CENTER_HORIZONTAL;
        qrLp.topMargin = dp(8);
        ivQr.setLayoutParams(qrLp);
        ivQr.setBackgroundResource(R.drawable.bg_input_field_14);
        ivQr.setPadding(dp(8), dp(8), dp(8), dp(8));
        ivQr.setImageResource(R.drawable.ic_vietqr_sample);

        String qrUrl = "https://img.vietqr.io/image/VCB-0901234567-compact2.png?amount=" + b.getTienCoc30() + "&addInfo=COC%20SAN%20" + b.getMaSan();
        Glide.with(this)
                .load(qrUrl)
                .placeholder(R.drawable.ic_vietqr_sample)
                .error(R.drawable.ic_vietqr_sample)
                .into(ivQr);
        root.addView(ivQr);

        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackgroundResource(R.drawable.bg_input_field_14);
        infoBox.setPadding(dp(14), dp(10), dp(14), dp(10));
        infoBox.addView(createKeyValueRow("Số tiền cọc (30%)", formatMoney(b.getTienCoc30()), true));
        infoBox.addView(createKeyValueRow("Nội dung CK", "COC SAN " + b.getMaSan() + " " + b.getSoDienThoai(), false));
        infoBox.addView(createKeyValueRow("Trạng thái", "Đang chờ nhân viên trực quầy xác nhận", false));
        root.addView(infoBox);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
        AppCompatButton btnClose = createPrimaryPillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showCustomerCompletedReceiptModal(final LichDatSan b) {
        int thuQuay = Math.max(0, b.getTienSan() - b.getTienCoc30());
        String svcText = (b.getChiTietDichVu() != null && !b.getChiTietDichVu().trim().isEmpty())
                ? b.getChiTietDichVu() : "Không gọi dịch vụ";
        DataStore.HoaDonChiTiet hd = new DataStore.HoaDonChiTiet(
                DataStore.getRealTodayCodePrefix() + "0" + b.getId(),
                DataStore.getRealTodayDateStr(),
                b.getTenSan(),
                b.getKhungGio(),
                b.getTenKhach(),
                b.getSoDienThoai(),
                b.getNhanVienThu(),
                "Ca Trực",
                b.getTienCoc30(),
                thuQuay,
                b.getTienDichVu(),
                svcText,
                "HOAN_THANH"
        );
        showAdminInvoiceReceiptModal(hd);
    }

    private ArrayList<DataStore.DonGoiDichVu> getServiceOrdersForBooking(int bookingId, int maSan) {
        ArrayList<DataStore.DonGoiDichVu> list = new ArrayList<>();
        for (DataStore.DonGoiDichVu d : DataStore.listDonDichVu) {
            if (d.bookingId == bookingId || d.maSan == maSan) {
                list.add(d);
            }
        }
        return list;
    }

    private View buildCompactServiceOrderRow(final DataStore.DonGoiDichVu ord, final LichDatSan booking, final boolean isStaffView) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource("CHO_GIAO".equals(ord.trangThai) ? R.drawable.bg_badge_gold : R.drawable.bg_note_mint);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        box.setLayoutParams(lp);

        LinearLayout rowTop = new LinearLayout(this);
        rowTop.setOrientation(LinearLayout.HORIZONTAL);
        rowTop.setGravity(Gravity.CENTER_VERTICAL);

        String payTag = ord.daTraQR ? "📲 Đã trả QR" : "🧾 Cộng bill";
        TextView tvCode = new TextView(this);
        tvCode.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvCode.setText("#" + ord.maDon + " • " + formatMoney(ord.tongTien) + " (" + payTag + ")");
        tvCode.setTextColor(Color.parseColor("#1F2937"));
        tvCode.setTextSize(12.2f);
        tvCode.setTypeface(null, Typeface.BOLD);
        rowTop.addView(tvCode);

        TextView tvBadge = createStatusPill(
                "CHO_GIAO".equals(ord.trangThai) ? "⏳ Chờ quầy giao" : "✅ Đã giao tận sân",
                "CHO_GIAO".equals(ord.trangThai) ? "CHO_DUYET" : "DA_COC");
        rowTop.addView(tvBadge);
        box.addView(rowTop);

        TextView tvItems = new TextView(this);
        tvItems.setText("🥤 " + ord.chiTietMon);
        tvItems.setTextColor(Color.parseColor("#065F46"));
        tvItems.setTextSize(12.5f);
        tvItems.setTypeface(null, Typeface.BOLD);
        tvItems.setPadding(0, dp(2), 0, 0);
        box.addView(tvItems);

        if ("CHO_GIAO".equals(ord.trangThai)) {
            TextView btnAct = new TextView(this);
            LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            actLp.topMargin = dp(6);
            btnAct.setLayoutParams(actLp);
            btnAct.setPadding(dp(10), dp(4), dp(10), dp(4));
            btnAct.setTextSize(11.5f);
            btnAct.setTypeface(null, Typeface.BOLD);

            if (isStaffView) {
                btnAct.setBackgroundResource(R.drawable.bg_pill_teal);
                btnAct.setText("✅ Xác nhận đã mang ra sân");
                btnAct.setTextColor(Color.WHITE);
                btnAct.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        ord.trangThai = "DA_GIAO";
                        renderScreen();
                        Toast.makeText(DaviesArenaActivity.this, "Đã xác nhận giao đơn #" + ord.maDon + " ra " + ord.tenSan, Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                btnAct.setBackgroundResource(R.drawable.bg_badge_bad);
                btnAct.setText("✕ Hủy lượt gọi nước này");
                btnAct.setTextColor(Color.parseColor("#991B1B"));
                btnAct.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        cancelCustomerServiceOrder(ord, booking);
                    }
                });
            }
            box.addView(btnAct);
        }
        return box;
    }

    private void cancelCustomerServiceOrder(DataStore.DonGoiDichVu ord, LichDatSan booking) {
        // Hoàn lại số lượng tồn kho cho từng món trong đơn
        for (java.util.Map.Entry<Integer, Integer> entry : ord.itemQuantities.entrySet()) {
            for (DichVuKho dv : DataStore.listDichVu) {
                if (dv.getId() == entry.getKey()) {
                    dv.setSoLuongTon(dv.getSoLuongTon() + entry.getValue());
                    sqlHelper.updateServiceAsync(dv.getId(), dv.getDonGia(), dv.getSoLuongTon());
                }
            }
        }
        DataStore.listDonDichVu.remove(ord);
        if (booking != null) {
            booking.setTienDichVu(Math.max(0, booking.getTienDichVu() - ord.tongTien));
            if (ord.daTraQR) {
                booking.setTienDichVuDaTraQR(Math.max(0, booking.getTienDichVuDaTraQR() - ord.tongTien));
                if (DataStore.caHienTaiDichVu >= ord.tongTien) {
                    DataStore.caHienTaiDichVu -= ord.tongTien;
                } else {
                    DataStore.doanhThuDichVu = Math.max(0, DataStore.doanhThuDichVu - ord.tongTien);
                }
            }
            rebuildBookingServiceSummary(booking);
        }
        renderScreen();
        UiPopupHelper.showWarningWithIcon(
                this,
                "🔄",
                "ĐÃ HỦY ĐƠN GỌI NƯỚC",
                "Đã hủy đơn #" + ord.maDon,
                "Đã hủy yêu cầu gọi (" + ord.chiTietMon + ") do quầy chưa giao ra sân.\n"
                        + (ord.daTraQR
                        ? ("Khoản tiền " + formatMoney(ord.tongTien) + " đã chuyển khoản qua VietQR được hoàn trả 100%.")
                        : ("Số tiền " + formatMoney(ord.tongTien) + " đã được trừ khỏi bill sân."))
        );
    }

    private void rebuildBookingServiceSummary(LichDatSan booking) {
        StringBuilder sb = new StringBuilder();
        for (DataStore.DonGoiDichVu d : DataStore.listDonDichVu) {
            if (d.bookingId == booking.getId() || d.maSan == booking.getMaSan()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(d.chiTietMon);
            }
        }
        booking.setChiTietDichVu(sb.toString());
    }

    /**
     * Tab 2 Khách hàng: Màn hình Gọi Nước & Phụ Kiện Tại Sân chuyên biệt
     * (Chọn sân nhận -> Lọc danh mục -> Chọn nhiều món vào giỏ -> Chọn ghi chú Đá/Ướp lạnh -> Gửi đơn & Theo dõi tiến trình)
     */
    private void renderCustomerDrinkShopTab() {
        tvHeaderTitle.setText("Gọi nước & Phụ kiện");
        tvHeaderSub.setText("Chọn nhiều món • Giao tận sân đang chơi");
        tvHeaderGlass.setVisibility(View.GONE);

        // 1. Tìm danh sách các sân đang chơi hoặc đã đặt cọc để giao nước
        final ArrayList<LichDatSan> activeCourts = new ArrayList<>();
        for (LichDatSan b : DataStore.listLichDat) {
            if ("DANG_CHOI".equals(b.getTrangThai()) || "DA_COC".equals(b.getTrangThai())) {
                activeCourts.add(b);
            }
        }

        if (activeCourts.isEmpty()) {
            LinearLayout empty = createWhiteCard();
            empty.addView(createMintNote("Bạn chưa có sân nào đang mở hoặc đã đặt cọc để nhận nước tại sân. Vui lòng đặt sân trước!"));
            containerDynamicBody.addView(empty);
            return;
        }

        LichDatSan selectedBooking = null;
        for (LichDatSan b : activeCourts) {
            if (b.getId() == customerDrinkBookingId) {
                selectedBooking = b;
                break;
            }
        }
        if (selectedBooking == null) {
            selectedBooking = activeCourts.get(0);
            customerDrinkBookingId = selectedBooking.getId();
        }
        final LichDatSan targetBooking = selectedBooking;
        final SanCauLong targetCourt = getCourtById(targetBooking.getMaSan());

        // ==================== 1. KHỐI CHỌN SÂN NHẬN ĐỒ GỌN GÀNG ====================
        LinearLayout courtPickCard = createWhiteCard();
        courtPickCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        courtPickCard.addView(createFieldLabel("📍 Giao tới sân của bạn"));

        LinearLayout courtChipRow = new LinearLayout(this);
        courtChipRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < activeCourts.size(); i++) {
            final LichDatSan b = activeCourts.get(i);
            boolean isSel = (b.getId() == targetBooking.getId());
            String prefix = "DANG_CHOI".equals(b.getTrangThai()) ? "🔴 " : "🟡 ";
            String lbl = prefix + b.getTenSan() + ("DANG_CHOI".equals(b.getTrangThai()) ? " (Đang chơi)" : " (Đặt trước)");
            courtChipRow.addView(createQuickFilterChip(lbl, isSel, i + 1 < activeCourts.size(), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    customerDrinkBookingId = b.getId();
                    renderScreen();
                }
            }));
        }
        courtPickCard.addView(courtChipRow);
        containerDynamicBody.addView(courtPickCard);

        // ==================== 2. BỘ LỌC DANH MỤC MÓN ====================
        LinearLayout catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams catLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        catLp.bottomMargin = dp(10);
        catRow.setLayoutParams(catLp);

        catRow.addView(createQuickFilterChip("Tất cả (" + DataStore.listDichVu.size() + ")",
                "ALL".equals(customerDrinkCategory), true, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerDrinkCategory = "ALL";
                        renderScreen();
                    }
                }));
        catRow.addView(createQuickFilterChip("🥤 Nước giải khát",
                "DRINK".equals(customerDrinkCategory), true, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerDrinkCategory = "DRINK";
                        renderScreen();
                    }
                }));
        catRow.addView(createQuickFilterChip("🏸 Cầu & Vợt",
                "EQUIP".equals(customerDrinkCategory), false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        customerDrinkCategory = "EQUIP";
                        renderScreen();
                    }
                }));
        containerDynamicBody.addView(catRow);

        // ==================== 3. DANH SÁCH MÓN GỌN GÀNG (CHỌN NHIỀU MÓN CÙNG LÚC) ====================
        LinearLayout menuCard = createWhiteCard();
        menuCard.setPadding(dp(12), dp(8), dp(12), dp(8));

        for (final DichVuKho item : DataStore.listDichVu) {
            String lower = item.getTenMon().toLowerCase();
            boolean isEquip = lower.contains("cầu") || lower.contains("vợt");
            if ("DRINK".equals(customerDrinkCategory) && isEquip) continue;
            if ("EQUIP".equals(customerDrinkCategory) && !isEquip) continue;

            final int currentQty = customerCart.containsKey(item.getId()) ? customerCart.get(item.getId()) : 0;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(8), dp(4), dp(8));
            if (currentQty > 0) {
                row.setBackgroundResource(R.drawable.bg_note_mint);
            }

            CardView cvImg = new CardView(this);
            LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(dp(46), dp(46));
            imgLp.rightMargin = dp(10);
            cvImg.setLayoutParams(imgLp);
            cvImg.setRadius(dp(10));
            cvImg.setCardElevation(0f);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageResource(getServiceDrawableRes(item.getTenMon()));
            cvImg.addView(iv);
            row.addView(cvImg);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(this);
            tvName.setText(item.getTenMon());
            tvName.setTextColor(Color.parseColor("#1F2937"));
            tvName.setTextSize(14f);
            tvName.setTypeface(null, Typeface.BOLD);
            info.addView(tvName);

            TextView tvPriceStock = new TextView(this);
            tvPriceStock.setText(formatMoney(item.getDonGia()) + "/" + item.getDonVi() + "  •  Còn " + item.getSoLuongTon());
            tvPriceStock.setTextColor(Color.parseColor("#6B7280"));
            tvPriceStock.setTextSize(12f);
            info.addView(tvPriceStock);
            row.addView(info);

            // Cụm nút [-] [Số lượng] [+] chọn vào giỏ không gây nhảy popup
            TextView btnMinus = new TextView(this);
            btnMinus.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
            btnMinus.setBackgroundResource(R.drawable.bg_input_field_14);
            btnMinus.setGravity(Gravity.CENTER);
            btnMinus.setText("−");
            btnMinus.setTextColor(Color.parseColor("#1F2937"));
            btnMinus.setTextSize(16f);
            btnMinus.setTypeface(null, Typeface.BOLD);
            btnMinus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (currentQty > 0) {
                        if (currentQty == 1) customerCart.remove(item.getId());
                        else customerCart.put(item.getId(), currentQty - 1);
                        renderScreen();
                    }
                }
            });

            TextView tvQty = new TextView(this);
            tvQty.setLayoutParams(new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
            tvQty.setGravity(Gravity.CENTER);
            tvQty.setText(String.valueOf(currentQty));
            tvQty.setTextColor(currentQty > 0 ? Color.parseColor("#065F46") : Color.parseColor("#6B7280"));
            tvQty.setTextSize(14.5f);
            tvQty.setTypeface(null, Typeface.BOLD);

            TextView btnPlus = new TextView(this);
            btnPlus.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
            btnPlus.setBackgroundResource(R.drawable.bg_pill_teal);
            btnPlus.setGravity(Gravity.CENTER);
            btnPlus.setText("+");
            btnPlus.setTextColor(Color.WHITE);
            btnPlus.setTextSize(16f);
            btnPlus.setTypeface(null, Typeface.BOLD);
            btnPlus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (currentQty < item.getSoLuongTon()) {
                        customerCart.put(item.getId(), currentQty + 1);
                        renderScreen();
                    } else {
                        Toast.makeText(DaviesArenaActivity.this, "Đã đạt tối đa tồn kho hiện có!", Toast.LENGTH_SHORT).show();
                    }
                }
            });

            row.addView(btnMinus);
            row.addView(tvQty);
            row.addView(btnPlus);
            menuCard.addView(row);
        }
        containerDynamicBody.addView(menuCard);

        // ==================== 4. GIỎ HÀNG, TUỲ CHỌN ĐÁ/ƯỚP LẠNH & GỬI YÊU CẦU GIAO ====================
        int totalCartItems = 0;
        int totalCartMoney = 0;
        final StringBuilder cartSummaryBuilder = new StringBuilder();
        for (DichVuKho item : DataStore.listDichVu) {
            int q = customerCart.containsKey(item.getId()) ? customerCart.get(item.getId()) : 0;
            if (q > 0) {
                totalCartItems += q;
                totalCartMoney += q * item.getDonGia();
                if (cartSummaryBuilder.length() > 0) cartSummaryBuilder.append(", ");
                cartSummaryBuilder.append(q).append("× ").append(item.getTenMon());
            }
        }

        LinearLayout cartCard = createWhiteCard();
        LinearLayout cartHeader = new LinearLayout(this);
        cartHeader.setOrientation(LinearLayout.HORIZONTAL);
        cartHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvCartTitle = new TextView(this);
        tvCartTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvCartTitle.setText("🛒 Đơn gọi ra " + targetBooking.getTenSan());
        tvCartTitle.setTextColor(Color.parseColor("#065F46"));
        tvCartTitle.setTextSize(15.5f);
        tvCartTitle.setTypeface(null, Typeface.BOLD);
        cartHeader.addView(tvCartTitle);

        if (totalCartItems > 0) {
            TextView btnClearCart = new TextView(this);
            btnClearCart.setText("Xoá chọn");
            btnClearCart.setTextColor(Color.parseColor("#DC2626"));
            btnClearCart.setTextSize(12f);
            btnClearCart.setTypeface(null, Typeface.BOLD);
            btnClearCart.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    customerCart.clear();
                    renderScreen();
                }
            });
            cartHeader.addView(btnClearCart);
        }
        cartCard.addView(cartHeader);

        // Hình thức thanh toán
        cartCard.addView(createFieldLabel("Hình thức thanh toán"));
        LinearLayout payRow = new LinearLayout(this);
        payRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams payRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        payRowLp.bottomMargin = dp(6);
        payRow.setLayoutParams(payRowLp);

        payRow.addView(createQuickFilterChip("🧾 Cộng vào bill sân", customerDrinkPayByBill, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerDrinkPayByBill = true;
                renderScreen();
            }
        }));
        payRow.addView(createQuickFilterChip("📲 VietQR trả ngay", !customerDrinkPayByBill, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerDrinkPayByBill = false;
                renderScreen();
            }
        }));
        cartCard.addView(payRow);

        if (totalCartItems > 0) {
            cartCard.addView(createKeyValueRow("Món đã chọn", cartSummaryBuilder.toString(), false));
        }
        cartCard.addView(createKeyValueRow("Tổng số lượng", totalCartItems + " món", false));
        cartCard.addView(createKeyValueRow("Tổng tiền đợt gọi này", formatMoney(totalCartMoney), true));

        final int finalTotalItems = totalCartItems;
        final int finalTotalMoney = totalCartMoney;
        final String finalSummary = cartSummaryBuilder.toString();

        String submitBtnLabel;
        if (totalCartItems <= 0) {
            submitBtnLabel = "Chọn món phía trên để gọi ra sân";
        } else if (customerDrinkPayByBill) {
            submitBtnLabel = "🚀 Gửi yêu cầu giao ra " + targetBooking.getTenSan() + " (" + formatMoney(totalCartMoney) + ")";
        } else {
            submitBtnLabel = "📲 Mở mã VietQR thanh toán & Gọi món (" + formatMoney(totalCartMoney) + ")";
        }

        AppCompatButton btnSubmitOrder = createPrimaryPillButton(submitBtnLabel);
        if (totalCartItems == 0) {
            btnSubmitOrder.setAlpha(0.55f);
        }
        btnSubmitOrder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (finalTotalItems <= 0) {
                    Toast.makeText(DaviesArenaActivity.this, "Vui lòng bấm [+] chọn ít nhất 1 món!", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (customerDrinkPayByBill) {
                    submitCustomerDrinkOrder(targetCourt, targetBooking, finalSummary, finalTotalMoney, false);
                } else {
                    showCustomerDrinkVietQrModal(targetCourt, targetBooking, finalSummary, finalTotalMoney);
                }
            }
        });
        cartCard.addView(btnSubmitOrder);
        containerDynamicBody.addView(cartCard);

        // ==================== 5. TIẾN TRÌNH ĐƠN GỌI NƯỚC CỦA SÂN ĐANG CHỌN ====================
        ArrayList<DataStore.DonGoiDichVu> courtOrders = getServiceOrdersForBooking(targetBooking.getId(), targetBooking.getMaSan());
        if (!courtOrders.isEmpty()) {
            containerDynamicBody.addView(createSectionHeading(
                    "Lịch sử gọi nước tại " + targetBooking.getTenSan() + " (" + courtOrders.size() + " lượt)"));
            LinearLayout ordWrap = createWhiteCard();
            ordWrap.addView(createKeyValueRow("Tổng tiền nước & phụ kiện",
                    formatMoney(targetBooking.getTienDichVu()), true));
            for (DataStore.DonGoiDichVu ord : courtOrders) {
                ordWrap.addView(buildCompactServiceOrderRow(ord, targetBooking, false));
            }
            containerDynamicBody.addView(ordWrap);
        }
    }

    /**
     * Modal Quét mã VietQR khi khách hàng chọn hình thức [📲 VietQR trả ngay] ở Tab Gọi Nước
     */
    private void showCustomerDrinkVietQrModal(final SanCauLong court, final LichDatSan booking,
                                              final String summaryText, final int totalMoney) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Quét VietQR thanh toán nước"));

        ImageView ivQr = new ImageView(this);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(186), dp(186));
        qrLp.gravity = Gravity.CENTER_HORIZONTAL;
        qrLp.topMargin = dp(8);
        ivQr.setLayoutParams(qrLp);
        ivQr.setBackgroundResource(R.drawable.bg_input_field_14);
        ivQr.setPadding(dp(8), dp(8), dp(8), dp(8));
        ivQr.setImageResource(R.drawable.ic_vietqr_sample);

        String qrUrl = "https://img.vietqr.io/image/VCB-0901234567-compact2.png?amount=" + totalMoney
                + "&addInfo=NUOC%20SAN%20" + booking.getMaSan();
        Glide.with(this)
                .load(qrUrl)
                .placeholder(R.drawable.ic_vietqr_sample)
                .error(R.drawable.ic_vietqr_sample)
                .into(ivQr);
        root.addView(ivQr);

        TextView tvBankBadge = createStatusPill("VietQR • Vietcombank", "DA_COC");
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.CENTER_HORIZONTAL;
        badgeLp.topMargin = dp(8);
        badgeLp.bottomMargin = dp(10);
        tvBankBadge.setLayoutParams(badgeLp);
        root.addView(tvBankBadge);

        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackgroundResource(R.drawable.bg_input_field_14);
        infoBox.setPadding(dp(14), dp(10), dp(14), dp(10));
        infoBox.addView(createKeyValueRow("Số tiền thanh toán", formatMoney(totalMoney), true));
        infoBox.addView(createKeyValueRow("Nội dung CK", "NUOC SAN " + booking.getMaSan() + " " + DataStore.currentCustomerPhone, false));
        infoBox.addView(createKeyValueRow("Giao tới", booking.getTenSan(), false));
        infoBox.addView(createKeyValueRow("Chi tiết món", summaryText, false));
        root.addView(infoBox);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnPaid = createPrimaryPillButton("Tôi đã chuyển khoản thanh toán");
        btnPaid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                submitCustomerDrinkOrder(court, booking, summaryText, totalMoney, true);
            }
        });
        root.addView(btnPaid);

        AppCompatButton btnCancel = createOutlinePillButton("Quay lại giỏ hàng");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }

    private void submitCustomerDrinkOrder(SanCauLong court, LichDatSan booking, String summaryText, int totalMoney, boolean paidByQr) {
        String payMethod = paidByQr ? "Đã thanh toán qua VietQR" : "Cộng vào bill cuối giờ";

        DataStore.DonGoiDichVu newOrder = new DataStore.DonGoiDichVu(
                DataStore.nextServiceOrderCode(),
                booking.getId(),
                booking.getMaSan(),
                booking.getTenSan(),
                "Vừa xong",
                summaryText,
                "",
                totalMoney,
                "CHO_GIAO",
                paidByQr
        );

        // Trừ tồn kho thực tế và đồng bộ SQL Server
        for (DichVuKho item : DataStore.listDichVu) {
            int q = customerCart.containsKey(item.getId()) ? customerCart.get(item.getId()) : 0;
            if (q > 0) {
                item.setSoLuongTon(Math.max(0, item.getSoLuongTon() - q));
                sqlHelper.updateServiceAsync(item.getId(), item.getDonGia(), item.getSoLuongTon());
                newOrder.itemQuantities.put(item.getId(), q);
            }
        }

        DataStore.listDonDichVu.add(0, newOrder);
        booking.setTienDichVu(booking.getTienDichVu() + totalMoney);
        if (paidByQr) {
            booking.setTienDichVuDaTraQR(booking.getTienDichVuDaTraQR() + totalMoney);
            DataStore.caHienTaiDichVu += totalMoney;
        }
        rebuildBookingServiceSummary(booking);
        customerCart.clear();
        renderScreen();

        UiPopupHelper.showSuccessWithIcon(
                this,
                "🚀",
                "ĐÃ GỬI ĐƠN TỚI QUẦY TRỰC",
                "Đơn #" + newOrder.maDon + " đang chờ giao ra " + booking.getTenSan() + "!",
                "• Món đã đặt: " + summaryText
                        + "\n• Thanh toán: " + payMethod
                        + "\n• Trị giá đơn: " + formatMoney(totalMoney)
                        + (paidByQr ? " (Đã khấu trừ, không thu lại lúc trả sân)." : " (Cộng vào bill thanh toán cuối giờ).")
        );
    }

    /**
     * Tab 3 Khách hàng: Tài khoản (Tách riêng 4 ô thống kê: Đang chơi | Sắp tới | Đã hoàn thành | Tổng chi tiêu)
     */
    private void renderCustomerAccountTab() {
        tvHeaderTitle.setText("Tài khoản");
        tvHeaderSub.setText("Hồ sơ thành viên & Thống kê đặt sân");
        tvHeaderGlass.setVisibility(View.GONE);

        int countPlaying = 0, countUpcoming = 0, countCompleted = 0;
        int spentCourt = 0, spentDrink = 0;
        for (LichDatSan b : DataStore.listLichDat) {
            if ("DANG_CHOI".equals(b.getTrangThai())) {
                countPlaying++;
                spentCourt += b.getTienCoc30();
                spentDrink += b.getTienDichVu();
            } else if ("CHO_DUYET".equals(b.getTrangThai()) || "DA_COC".equals(b.getTrangThai())) {
                countUpcoming++;
                spentCourt += b.getTienCoc30();
                spentDrink += b.getTienDichVu();
            } else if ("HOAN_THANH".equals(b.getTrangThai())) {
                countCompleted++;
                spentCourt += b.getTienSan();
                spentDrink += b.getTienDichVu();
            }
        }
        final int totalSpent = spentCourt + spentDrink;
        final int finalSpentCourt = spentCourt;
        final int finalSpentDrink = spentDrink;

        // 1. Thẻ Hồ sơ cá nhân + Nút chỉnh sửa thông tin (Căn dòng thẳng hàng, không tràn chữ)
        LinearLayout profileCard = createWhiteCard();
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, dp(8));

        TextView tvTitle = new TextView(this);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvTitle.setText("👤 Hồ sơ cá nhân");
        tvTitle.setTextColor(Color.parseColor("#065F46"));
        tvTitle.setTextSize(16.5f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        topRow.addView(tvTitle);
        topRow.addView(createStatusPill("Hạng Vàng • VIP", "DA_COC"));
        profileCard.addView(topRow);

        profileCard.addView(createKeyValueRow("Họ và tên", currentUserName, false));
        profileCard.addView(createKeyValueRow("Số điện thoại", DataStore.currentCustomerPhone, false));
        profileCard.addView(createKeyValueRow("Vai trò tài khoản", "Khách hàng thành viên", false));

        AppCompatButton btnEditProfile = createOutlinePillButton("✏️ Chỉnh sửa thông tin cá nhân");
        btnEditProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCustomerEditProfileModal();
            }
        });
        profileCard.addView(btnEditProfile);
        containerDynamicBody.addView(profileCard);

        // 2. Lưới 2x2: Tách riêng 4 ô thống kê (Chạm vào từng ô chuyển thẳng tới danh sách đó)
        containerDynamicBody.addView(createSectionHeading("Thống kê hoạt động (Chạm để xem chi tiết)"));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(10);
        row1.setLayoutParams(rowLp);

        LinearLayout kpiPlaying = createKpiMiniCard("🔴 Sân đang chơi", countPlaying + " sân", true);
        kpiPlaying.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentTab = 1;
                customerBookingSubTab = 0;
                renderScreen();
            }
        });
        row1.addView(kpiPlaying);

        LinearLayout kpiUpcoming = createKpiMiniCard("🟡 Lịch sắp tới", countUpcoming + " lịch", false);
        kpiUpcoming.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentTab = 1;
                customerBookingSubTab = 1;
                renderScreen();
            }
        });
        row1.addView(kpiUpcoming);
        containerDynamicBody.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setLayoutParams(rowLp);

        LinearLayout kpiCompleted = createKpiMiniCard("✅ Đã hoàn thành", countCompleted + " đơn", true);
        kpiCompleted.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentTab = 1;
                customerBookingSubTab = 2;
                renderScreen();
            }
        });
        row2.addView(kpiCompleted);

        LinearLayout kpiSpent = createKpiMiniCard("💰 Tổng chi tiêu", formatMoney(totalSpent), false);
        kpiSpent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UiPopupHelper.showInfo(
                        DaviesArenaActivity.this,
                        "💰",
                        "CHI TIẾT CHI TIÊU",
                        "Tổng chi tiêu: " + formatMoney(totalSpent),
                        "• Tiền thuê sân & đặt cọc: " + formatMoney(finalSpentCourt)
                                + "\n• Tiền gọi nước & phụ kiện tại sân: " + formatMoney(finalSpentDrink)
                );
            }
        });
        row2.addView(kpiSpent);
        containerDynamicBody.addView(row2);

        // 3. Lịch sử đánh giá nhân viên của khách hàng
        containerDynamicBody.addView(createSectionHeading("Đánh giá nhân viên bạn đã gửi"));
        int myRevCount = 0;
        for (DataStore.ReviewItem r : DataStore.listReview) {
            if (myRevCount < 3) {
                containerDynamicBody.addView(buildReviewCardView(r, true));
                myRevCount++;
            }
        }
    }

    private void showCustomerEditProfileModal() {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Chỉnh sửa thông tin cá nhân"));

        root.addView(createFieldLabel("Họ và tên"));
        final EditText edtName = new EditText(this);
        edtName.setBackgroundResource(R.drawable.bg_input_field_14);
        edtName.setPadding(dp(12), dp(10), dp(12), dp(10));
        edtName.setText(currentUserName);
        edtName.setTextColor(Color.parseColor("#1F2937"));
        edtName.setTextSize(14f);
        root.addView(edtName);

        root.addView(createFieldLabel("Số điện thoại liên hệ"));
        final EditText edtPhone = createEditableNumberBox(DataStore.currentCustomerPhone);
        root.addView(edtPhone);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
        AppCompatButton btnSave = createPrimaryPillButton("💾 Lưu thông tin");
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = edtName.getText().toString().trim();
                String p = edtPhone.getText().toString().trim();
                if (!n.isEmpty()) currentUserName = n;
                if (!p.isEmpty()) DataStore.currentCustomerPhone = p;
                dlg.dismiss();
                renderScreen();
                Toast.makeText(DaviesArenaActivity.this, "Đã cập nhật hồ sơ thành viên!", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(btnSave);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    // ==================== ROLE 2: NHÂN VIÊN TRỰC QUẦY ====================

    /**
     * Tab 0 Nhân viên: Sơ đồ sân + 4 ô thống kê màu + Lưới 6 sân có đồng hồ đếm giây thực tế (Giống hệt Ảnh 6)
     */
    private void renderStaffCourtMapTab() {
        tvHeaderTitle.setText("Sơ đồ sân");
        tvHeaderSub.setText("Cập nhật thời gian thực");
        tvHeaderGlass.setVisibility(View.GONE);

        // Thẻ 4 ô màu: Trống (Xanh), Đã cọc (Vàng), Đang chơi (Đỏ), Bảo trì (Xám)
        int cFree = 0, cBooked = 0, cPlaying = 0, cMaint = 0;
        for (SanCauLong s : DataStore.listSan) {
            if ("TRONG".equals(s.getTrangThai())) cFree++;
            else if ("DA_DAT".equals(s.getTrangThai())) cBooked++;
            else if ("DANG_CHOI".equals(s.getTrangThai())) cPlaying++;
            else cMaint++;
        }

        LinearLayout statCard = createWhiteCard();
        LinearLayout statRow = new LinearLayout(this);
        statRow.setOrientation(LinearLayout.HORIZONTAL);
        statRow.addView(createColoredStatBox(String.valueOf(cFree), "Trống", R.drawable.bg_court_free, true));
        statRow.addView(createColoredStatBox(String.valueOf(cBooked), "Đã cọc", R.drawable.bg_court_booked, true));
        statRow.addView(createColoredStatBox(String.valueOf(cPlaying), "Đang chơi", R.drawable.bg_court_playing, true));
        statRow.addView(createColoredStatBox(String.valueOf(cMaint), "Bảo trì", R.drawable.bg_court_maint, false));
        statCard.addView(statRow);
        containerDynamicBody.addView(statCard);

        // Thanh Chuông Thông Báo Quầy Trực (Bấm vào mở Popup Chuông Thông Báo: Khách đặt cọc cần duyệt | Khách đã thanh toán sân | Khách gọi nước)
        int pendingDepCount = countPendingDeposits();
        int pendingDrinkCount = 0;
        for (DataStore.DonGoiDichVu d : DataStore.listDonDichVu) {
            if ("CHO_GIAO".equals(d.trangThai)) pendingDrinkCount++;
        }
        LinearLayout bellBarCard = createWhiteCard();
        bellBarCard.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout bellRow = new LinearLayout(this);
        bellRow.setOrientation(LinearLayout.HORIZONTAL);
        bellRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvBellTitle = new TextView(this);
        tvBellTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String bellSummary = (pendingDepCount > 0 ? (pendingDepCount + " cọc chờ duyệt") : "0 cọc chờ")
                + " • " + (pendingDrinkCount > 0 ? (pendingDrinkCount + " đơn nước") : "Đã thanh toán sân");
        tvBellTitle.setText("🔔 Thông báo quầy (" + bellSummary + ")");
        tvBellTitle.setTextColor(Color.parseColor("#065F46"));
        tvBellTitle.setTextSize(13.5f);
        tvBellTitle.setTypeface(null, Typeface.BOLD);
        bellRow.addView(tvBellTitle);

        TextView tvOpenBell = createStatusPill(
                (pendingDepCount + pendingDrinkCount) > 0 ? "Xem & Duyệt ngay" : "Xem lịch sử",
                (pendingDepCount + pendingDrinkCount) > 0 ? "CHO_DUYET" : "DA_COC");
        bellRow.addView(tvOpenBell);
        bellBarCard.addView(bellRow);
        bellBarCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffBellNotificationModal();
            }
        });
        containerDynamicBody.addView(bellBarCard);

        // Lưới 2 cột 6 sân trực quan (Chiều cao đồng đều, bấm vào sân nào xem được toàn bộ thông tin nước & thanh toán của sân đó)
        containerDynamicBody.addView(buildCourtGridView(false));
    }

    /**
     * Popup Chuông Thông Báo cho Nhân viên:
     * 1. Khách hàng vừa đặt cọc 30% cần duyệt ngay trong popup
     * 2. Khách hàng gọi nước từ App cần giao ra sân hoặc đã thanh toán QR
     * 3. Khách hàng đã thanh toán sân (Đã cọc 30% / Đã tất toán 100% khi trả sân)
     */
    private void showStaffBellNotificationModal() {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("🔔 Thông báo quầy trực"));

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        // 1. Mục: Khách đặt cọc cần duyệt
        ArrayList<LichDatSan> pendingDeposits = new ArrayList<>();
        for (LichDatSan b : DataStore.listLichDat) {
            if ("CHO_DUYET".equals(b.getTrangThai())) {
                pendingDeposits.add(b);
            }
        }
        root.addView(createFieldLabel("🟡 Khách đặt cọc VietQR cần duyệt (" + pendingDeposits.size() + ")"));
        if (pendingDeposits.isEmpty()) {
            root.addView(createInputBox("Không có đơn đặt cọc nào đang chờ duyệt."));
        } else {
            for (final LichDatSan b : pendingDeposits) {
                LinearLayout depBox = new LinearLayout(this);
                depBox.setOrientation(LinearLayout.VERTICAL);
                depBox.setBackgroundResource(R.drawable.bg_badge_gold);
                depBox.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(8);
                depBox.setLayoutParams(lp);

                TextView tvHead = new TextView(this);
                tvHead.setText("🏸 " + b.getTenSan() + " • Khách: " + b.getTenKhach() + " (" + b.getSoDienThoai() + ")");
                tvHead.setTextColor(Color.parseColor("#92400E"));
                tvHead.setTextSize(13.5f);
                tvHead.setTypeface(null, Typeface.BOLD);
                depBox.addView(tvHead);

                TextView tvSub = new TextView(this);
                tvSub.setText("Khung giờ: " + b.getKhungGio() + "\nĐã chuyển khoản cọc 30%: " + formatMoney(b.getTienCoc30()));
                tvSub.setTextColor(Color.parseColor("#1F2937"));
                tvSub.setTextSize(12.5f);
                tvSub.setPadding(0, dp(3), 0, dp(6));
                depBox.addView(tvSub);

                LinearLayout btnRow = new LinearLayout(this);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);

                TextView btnApproveNow = createQuickFilterChip("✓ Duyệt cọc ngay", true, true, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        b.setTrangThai("DA_COC");
                        SanCauLong court = getCourtById(b.getMaSan());
                        if (court != null) {
                            court.setTrangThai("DA_DAT");
                            sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "DA_DAT");
                        }
                        DataStore.caHienTaiCocQR += b.getTienCoc30();
                        DataStore.listHoaDonCaHienTai.add(0, new DataStore.HoaDonChiTiet(
                                "HD-CA-0" + (DataStore.listHoaDonCaHienTai.size() + 1),
                                DataStore.getRealTodayDateStr(), b.getTenSan(), b.getKhungGio(),
                                b.getTenKhach(), b.getSoDienThoai(), currentUserName, "Ca Hiện Tại",
                                b.getTienCoc30(), 0, 0, "Đã cọc 30% qua VietQR", "DA_COC"
                        ));
                        dlg.dismiss();
                        renderScreen();
                        UiPopupHelper.showSuccessWithIcon(
                                DaviesArenaActivity.this,
                                "✅",
                                "DUYỆT CỌC VIETQR",
                                "Đã duyệt cọc " + b.getTenSan() + " thành công!",
                                "Khoản cọc " + formatMoney(b.getTienCoc30()) + " đã cộng vào Doanh thu ca hiện tại của bạn.\n"
                                        + "Khi kết thúc ca trực, hãy bấm [Kết ca & Bàn giao] để chuyển sang báo cáo Quản lý."
                        );
                    }
                });
                btnRow.addView(btnApproveNow);

                TextView btnGoTab = createQuickFilterChip("Mở tab Duyệt cọc", false, false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        currentTab = 1;
                        renderScreen();
                    }
                });
                btnRow.addView(btnGoTab);
                depBox.addView(btnRow);
                root.addView(depBox);
            }
        }

        // 2. Mục: Khách gọi nước từ App
        ArrayList<DataStore.DonGoiDichVu> pendingDrinks = new ArrayList<>();
        for (DataStore.DonGoiDichVu d : DataStore.listDonDichVu) {
            if ("CHO_GIAO".equals(d.trangThai)) {
                pendingDrinks.add(d);
            }
        }
        if (!pendingDrinks.isEmpty()) {
            root.addView(createFieldLabel("🥤 Khách gọi nước chờ giao ra sân (" + pendingDrinks.size() + ")"));
            for (final DataStore.DonGoiDichVu ord : pendingDrinks) {
                root.addView(buildCompactServiceOrderRow(ord, null, true));
            }
        }

        // 3. Mục: Thông báo khách hàng đã thanh toán sân & nước
        root.addView(createFieldLabel("✅ Khách hàng đã thanh toán sân & đặt cọc"));
        for (final LichDatSan b : DataStore.listLichDat) {
            if ("HOAN_THANH".equals(b.getTrangThai()) || "DA_COC".equals(b.getTrangThai()) || "DANG_CHOI".equals(b.getTrangThai())) {
                LinearLayout payRow = new LinearLayout(this);
                payRow.setOrientation(LinearLayout.VERTICAL);
                payRow.setBackgroundResource(R.drawable.bg_note_mint);
                payRow.setPadding(dp(12), dp(8), dp(12), dp(8));
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.bottomMargin = dp(6);
                payRow.setLayoutParams(pLp);

                String statusTitle;
                if ("HOAN_THANH".equals(b.getTrangThai())) {
                    int totalBill = b.getTienSan() + b.getTienDichVu();
                    statusTitle = "💰 " + b.getTenSan() + " • Đã thanh toán đủ 100% (" + formatMoney(totalBill) + ")";
                } else if ("DANG_CHOI".equals(b.getTrangThai())) {
                    statusTitle = "🔴 " + b.getTenSan() + " • Đã trả cọc " + formatMoney(b.getTienCoc30())
                            + (b.getTienDichVu() > 0 ? (" • Nước: " + formatMoney(b.getTienDichVu())) : " • Chưa gọi nước");
                } else {
                    statusTitle = "📲 " + b.getTenSan() + " • Đã thanh toán cọc QR (" + formatMoney(b.getTienCoc30()) + ")";
                }

                TextView tvP1 = new TextView(this);
                tvP1.setText(statusTitle);
                tvP1.setTextColor(Color.parseColor("#065F46"));
                tvP1.setTextSize(13f);
                tvP1.setTypeface(null, Typeface.BOLD);
                payRow.addView(tvP1);

                String drinkInfo = (b.getChiTietDichVu() != null && !b.getChiTietDichVu().trim().isEmpty())
                        ? ("Món đã gọi: " + b.getChiTietDichVu())
                        : "Chưa gọi thêm nước";
                TextView tvP2 = new TextView(this);
                tvP2.setText("Khách: " + b.getTenKhach() + " • " + drinkInfo);
                tvP2.setTextColor(Color.parseColor("#374151"));
                tvP2.setTextSize(12f);
                payRow.addView(tvP2);

                payRow.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        SanCauLong c = getCourtById(b.getMaSan());
                        if (c != null) {
                            handleStaffCourtClick(c);
                        }
                    }
                });
                root.addView(payRow);
            }
        }

        AppCompatButton btnClose = createOutlinePillButton("Đóng thông báo");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    /**
     * Tab 1 Nhân viên: Duyệt cọc (Giống hệt Ảnh 7)
     */
    private void renderStaffApproveDepositTab() {
        tvHeaderTitle.setText("Duyệt cọc");
        tvHeaderSub.setText("Xác nhận khách đã chuyển khoản");
        tvHeaderGlass.setVisibility(View.GONE);

        ArrayList<LichDatSan> pendingList = new ArrayList<>();
        for (LichDatSan b : DataStore.listLichDat) {
            if ("CHO_DUYET".equals(b.getTrangThai())) {
                pendingList.add(b);
            }
        }

        if (pendingList.isEmpty()) {
            LinearLayout emptyCard = createWhiteCard();
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("Không có đơn nào chờ duyệt 🎉");
            tvEmpty.setTextColor(Color.parseColor("#1F2937"));
            tvEmpty.setTextSize(14.5f);
            emptyCard.addView(tvEmpty);
            containerDynamicBody.addView(emptyCard);
            return;
        }

        for (final LichDatSan b : pendingList) {
            LinearLayout card = createWhiteCard();

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvTitle = new TextView(this);
            tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvTitle.setText(b.getTenSan() + " • " + b.getGioMoc());
            tvTitle.setTextColor(Color.parseColor("#1F2937"));
            tvTitle.setTextSize(15.5f);
            tvTitle.setTypeface(null, Typeface.BOLD);

            topRow.addView(tvTitle);
            topRow.addView(createStatusPill("Chờ xác nhận cọc", "CHO_DUYET"));
            card.addView(topRow);

            card.addView(createKeyValueRow("Khách hàng", b.getTenKhach() + " (" + b.getSoDienThoai() + ")", false));
            card.addView(createKeyValueRow("Khung giờ", b.getKhungGio(), false));
            card.addView(createKeyValueRow("Nội dung CK", "COC SAN " + b.getMaSan() + " " + b.getSoDienThoai(), false));
            card.addView(createKeyValueRow("Cọc cần nhận (30%)", formatMoney(b.getTienCoc30()), true));

            AppCompatButton btnApprove = createPrimaryPillButton("Xác nhận đã nhận cọc 30%");
            btnApprove.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    b.setTrangThai("DA_COC");
                    SanCauLong court = getCourtById(b.getMaSan());
                    if (court != null) {
                        court.setTrangThai("DA_DAT");
                        sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "DA_DAT");
                    }
                    DataStore.caHienTaiCocQR += b.getTienCoc30();
                    DataStore.listHoaDonCaHienTai.add(0, new DataStore.HoaDonChiTiet(
                            "HD-CA-0" + (DataStore.listHoaDonCaHienTai.size() + 1),
                            DataStore.getRealTodayDateStr(), b.getTenSan(), b.getKhungGio(),
                            b.getTenKhach(), b.getSoDienThoai(), currentUserName, "Ca Hiện Tại",
                            b.getTienCoc30(), 0, 0, "Đã cọc 30% qua VietQR", "DA_COC"
                    ));
                    renderScreen();
                    UiPopupHelper.showSuccessWithIcon(
                            DaviesArenaActivity.this,
                            "✅",
                            "DUYỆT CỌC VIETQR",
                            "Xác nhận cọc 30% thành công!",
                            "Đã ghi nhận khoản cọc " + formatMoney(b.getTienCoc30()) + " vào Doanh thu ca hiện tại.\n"
                                    + "Bấm [Kết ca & Bàn giao] ở cuối ca trực để đồng bộ sang báo cáo Quản lý."
                    );
                }
            });
            card.addView(btnApprove);

            AppCompatButton btnReject = createOutlinePillButton("Từ chối / Chưa nhận được cọc");
            btnReject.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    b.setTrangThai("DA_HUY");
                    renderScreen();
                    UiPopupHelper.showWarningWithIcon(
                            DaviesArenaActivity.this,
                            "⚠️",
                            "TỪ CHỐI ĐƠN CỌC",
                            "Đã hủy đơn chờ duyệt!",
                            "Đơn đặt " + b.getTenSan() + " của khách " + b.getTenKhach() + " đã được hủy do chưa ghi nhận chuyển khoản cọc."
                    );
                }
            });
            card.addView(btnReject);

            containerDynamicBody.addView(card);
        }
    }

    /**
     * Tab 2 Nhân viên: Lịch Ca Trực (Hỗ trợ chọn ngày cụ thể bằng DatePicker + Chuyển tuần trước/sau + Thanh 7 ngày T2..CN + Thẻ cột dọc nét đứt bên trái + Nút Hôm nay, phối màu Emerald Mint của Davies Arena)
     */
    private void renderStaffShiftScheduleTab() {
        DataStore.initIfEmpty();

        if (staffSelectedShiftDayIdx < 0 || staffSelectedShiftDayIdx >= 7) {
            staffSelectedShiftDayIdx = 3;
        }

        // Tính 7 ngày thực tế (T2..CN) của tuần đang chọn dựa trên staffShiftYear, staffShiftMonth, staffShiftWeekMondayDay
        java.util.Calendar calMonday = java.util.Calendar.getInstance();
        calMonday.set(staffShiftYear, staffShiftMonth - 1, staffShiftWeekMondayDay, 0, 0, 0);

        final String[] dayShorts = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
        final String[] dayFullNames = {"Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"};
        final String[] dayNums = new String[7];
        final String[] fullDates = new String[7];
        final String[] shortDateKeys = new String[7];
        final boolean[] isTodayArr = new boolean[7];

        final int realTodayDay = DataStore.getRealTodayDay();
        final int realTodayMonth = DataStore.getRealTodayMonth();
        final int realTodayYear = DataStore.getRealTodayYear();

        for (int i = 0; i < 7; i++) {
            java.util.Calendar c = (java.util.Calendar) calMonday.clone();
            c.add(java.util.Calendar.DAY_OF_MONTH, i);
            int d = c.get(java.util.Calendar.DAY_OF_MONTH);
            int m = c.get(java.util.Calendar.MONTH) + 1;
            int y = c.get(java.util.Calendar.YEAR);
            dayNums[i] = String.format(Locale.getDefault(), "%02d", d);
            shortDateKeys[i] = String.format(Locale.getDefault(), "%02d/%02d/%04d", d, m, y);
            fullDates[i] = String.format(Locale.getDefault(), "%s, %02d/%02d/%04d", dayFullNames[i], d, m, y);
            isTodayArr[i] = (d == realTodayDay && m == realTodayMonth && y == realTodayYear);
        }

        java.util.Calendar calSunday = (java.util.Calendar) calMonday.clone();
        calSunday.add(java.util.Calendar.DAY_OF_MONTH, 6);
        int monD = calMonday.get(java.util.Calendar.DAY_OF_MONTH);
        int monM = calMonday.get(java.util.Calendar.MONTH) + 1;
        int sunD = calSunday.get(java.util.Calendar.DAY_OF_MONTH);
        int sunM = calSunday.get(java.util.Calendar.MONTH) + 1;
        int weekOfMonth = ((monD - 1) / 7) + 1;
        String rangeLabel = String.format(Locale.getDefault(), "%02d/%02d – %02d/%02d", monD, monM, sunD, sunM);

        tvHeaderTitle.setText("Lịch ca trực");
        tvHeaderSub.setText("Tuần " + weekOfMonth + " (" + rangeLabel + ") • Chạm lịch để chọn ngày cụ thể");
        tvHeaderGlass.setVisibility(View.GONE);

        final DataStore.ShiftDaySchedule s = DataStore.listLichPhanCa.get(staffSelectedShiftDayIdx);
        final String myName = DataStore.listNhanVien.get(selectedStaffIndex).getHoTen();
        final String activeDateKey = shortDateKeys[staffSelectedShiftDayIdx];

        // ==================== 1. THẺ LỊCH TUẦN 7 NGÀY + CHỌN NGÀY CỤ THỂ (DATE PICKER) & CHUYỂN TUẦN ====================
        LinearLayout calCard = createWhiteCard();
        calCard.setPadding(dp(12), dp(14), dp(12), dp(14));

        // Dòng tiêu đề kỳ trực + Nút [<] [Chọn ngày cụ thể 📅] [>] + Lọc ca
        LinearLayout topPeriodRow = new LinearLayout(this);
        topPeriodRow.setOrientation(LinearLayout.HORIZONTAL);
        topPeriodRow.setGravity(Gravity.CENTER_VERTICAL);
        topPeriodRow.setPadding(dp(2), 0, dp(2), dp(10));

        // Nút lùi 1 tuần [◀]
        TextView btnPrevWeek = new TextView(this);
        btnPrevWeek.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(34)));
        btnPrevWeek.setBackgroundResource(R.drawable.bg_input_field_14);
        btnPrevWeek.setGravity(Gravity.CENTER);
        btnPrevWeek.setText("◀");
        btnPrevWeek.setTextColor(Color.parseColor("#065F46"));
        btnPrevWeek.setTextSize(12.5f);
        btnPrevWeek.setTypeface(null, Typeface.BOLD);
        btnPrevWeek.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftStaffWeekByDays(-7);
            }
        });
        topPeriodRow.addView(btnPrevWeek);

        LinearLayout periodCol = new LinearLayout(this);
        periodCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pColLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pColLp.leftMargin = dp(8);
        pColLp.rightMargin = dp(6);
        periodCol.setLayoutParams(pColLp);

        TextView tvSubTitle = new TextView(this);
        tvSubTitle.setText("Lịch Ca Trực • Chạm chọn ngày 📅");
        tvSubTitle.setTextColor(Color.parseColor("#6B7280"));
        tvSubTitle.setTextSize(11f);
        tvSubTitle.setTypeface(null, Typeface.BOLD);
        periodCol.addView(tvSubTitle);

        TextView tvMainPeriod = new TextView(this);
        tvMainPeriod.setSingleLine(true);
        tvMainPeriod.setText("T" + monM + "/" + staffShiftYear + " (" + rangeLabel + ") ⌄");
        tvMainPeriod.setTextColor(Color.parseColor("#065F46"));
        tvMainPeriod.setTextSize(13.5f);
        tvMainPeriod.setTypeface(null, Typeface.BOLD);
        periodCol.addView(tvMainPeriod);

        periodCol.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffShiftDatePicker();
            }
        });
        topPeriodRow.addView(periodCol);

        // Nút tiến 1 tuần [▶]
        TextView btnNextWeek = new TextView(this);
        LinearLayout.LayoutParams nwLp = new LinearLayout.LayoutParams(dp(32), dp(34));
        nwLp.rightMargin = dp(6);
        btnNextWeek.setLayoutParams(nwLp);
        btnNextWeek.setBackgroundResource(R.drawable.bg_input_field_14);
        btnNextWeek.setGravity(Gravity.CENTER);
        btnNextWeek.setText("▶");
        btnNextWeek.setTextColor(Color.parseColor("#065F46"));
        btnNextWeek.setTextSize(12.5f);
        btnNextWeek.setTypeface(null, Typeface.BOLD);
        btnNextWeek.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftStaffWeekByDays(7);
            }
        });
        topPeriodRow.addView(btnNextWeek);

        // Nút lọc nhanh: [Đủ 3 ca] / [Ca của tôi]
        TextView btnToggleMyShift = new TextView(this);
        btnToggleMyShift.setBackgroundResource(staffFilterOnlyMyShift ? R.drawable.bg_pill_teal : R.drawable.bg_note_mint);
        btnToggleMyShift.setPadding(dp(9), dp(6), dp(9), dp(6));
        btnToggleMyShift.setText(staffFilterOnlyMyShift ? "👤 Ca của tôi" : "👥 Đủ 3 ca");
        btnToggleMyShift.setTextColor(staffFilterOnlyMyShift ? Color.WHITE : Color.parseColor("#065F46"));
        btnToggleMyShift.setTextSize(11f);
        btnToggleMyShift.setTypeface(null, Typeface.BOLD);
        btnToggleMyShift.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                staffFilterOnlyMyShift = !staffFilterOnlyMyShift;
                renderScreen();
            }
        });
        topPeriodRow.addView(btnToggleMyShift);
        calCard.addView(topPeriodRow);

        // Dòng hiển thị tài khoản nhân viên đang đăng nhập (Tách riêng 3 tài khoản hungnv / maitran / namle)
        LinearLayout myAccountChip = new LinearLayout(this);
        myAccountChip.setOrientation(LinearLayout.HORIZONTAL);
        myAccountChip.setGravity(Gravity.CENTER_VERTICAL);
        myAccountChip.setBackgroundResource(R.drawable.bg_input_field_14);
        myAccountChip.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        acLp.bottomMargin = dp(10);
        myAccountChip.setLayoutParams(acLp);

        TextView tvMyStaffName = new TextView(this);
        tvMyStaffName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvMyStaffName.setText("👤 Tài khoản trực: " + myName);
        tvMyStaffName.setTextColor(Color.parseColor("#065F46"));
        tvMyStaffName.setTextSize(13f);
        tvMyStaffName.setTypeface(null, Typeface.BOLD);
        myAccountChip.addView(tvMyStaffName);

        myAccountChip.addView(createStatusPill(
                DataStore.listNhanVien.get(selectedStaffIndex).getChucVu(), "DA_COC"));
        calCard.addView(myAccountChip);

        // Thanh 7 ngày ngang của tuần đang chọn (T2 .. CN)
        LinearLayout weekRow = new LinearLayout(this);
        weekRow.setOrientation(LinearLayout.HORIZONTAL);
        weekRow.setGravity(Gravity.CENTER_VERTICAL);

        for (int i = 0; i < 7; i++) {
            final int dayIdx = i;
            final boolean isSelected = (i == staffSelectedShiftDayIdx);
            final boolean isToday = isTodayArr[i];
            DataStore.ShiftDaySchedule dayData = DataStore.listLichPhanCa.get(i);

            boolean hasMorning = myName.equals(dayData.nvCaSang);
            boolean hasAfternoon = myName.equals(dayData.nvCaChieu);
            boolean hasEvening = myName.equals(dayData.nvCaToi);

            LinearLayout dayCell = new LinearLayout(this);
            dayCell.setOrientation(LinearLayout.VERTICAL);
            dayCell.setGravity(Gravity.CENTER);
            dayCell.setPadding(0, dp(6), 0, dp(6));
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, dp(66), 1f);
            if (i < 6) cellLp.rightMargin = dp(4);
            dayCell.setLayoutParams(cellLp);

            GradientDrawable cellBg = new GradientDrawable();
            cellBg.setCornerRadius(dp(10));
            if (isSelected) {
                cellBg.setColor(Color.parseColor("#D1FAE5"));
                cellBg.setStroke(dp(1), Color.parseColor("#0D9488"));
            } else if (isToday) {
                cellBg.setColor(Color.WHITE);
                cellBg.setStroke(dp(1), Color.parseColor("#0D9488"));
            } else {
                cellBg.setColor(Color.TRANSPARENT);
            }
            dayCell.setBackground(cellBg);

            TextView tvNum = new TextView(this);
            tvNum.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tvNum.setGravity(Gravity.CENTER);
            tvNum.setText(dayNums[i]);
            tvNum.setTextColor(isSelected ? Color.parseColor("#065F46") : Color.parseColor("#111827"));
            tvNum.setTextSize(15f);
            tvNum.setTypeface(null, Typeface.BOLD);
            dayCell.addView(tvNum);

            TextView tvDow = new TextView(this);
            tvDow.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tvDow.setGravity(Gravity.CENTER);
            tvDow.setText(dayShorts[i]);
            tvDow.setTextColor(isSelected ? Color.parseColor("#065F46") : Color.parseColor("#6B7280"));
            tvDow.setTextSize(11.5f);
            tvDow.setPadding(0, dp(2), 0, dp(3));
            dayCell.addView(tvDow);

            // Chấm màu báo ca trực ở dưới mỗi ngày giống hệt ảnh mẫu
            LinearLayout dotsRow = new LinearLayout(this);
            dotsRow.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dotsRow.setOrientation(LinearLayout.HORIZONTAL);
            dotsRow.setGravity(Gravity.CENTER);

            if (hasMorning) {
                dotsRow.addView(createCalendarDot("#0D9488"));
            }
            if (hasAfternoon) {
                dotsRow.addView(createCalendarDot("#F59E0B"));
            }
            if (hasEvening) {
                dotsRow.addView(createCalendarDot("#0284C7"));
            }
            if (!hasMorning && !hasAfternoon && !hasEvening) {
                dotsRow.addView(createCalendarDot("#D1D5DB"));
            }
            dayCell.addView(dotsRow);

            dayCell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    staffSelectedShiftDayIdx = dayIdx;
                    renderScreen();
                }
            });
            weekRow.addView(dayCell);
        }
        calCard.addView(weekRow);

        // Đường kẻ mảnh + Dòng Thứ Ngày Tháng căn giữa bên dưới thanh 7 ngày (Chạm vào cũng mở DatePicker chọn ngày bất kỳ)
        View div = new View(this);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.topMargin = dp(10);
        divLp.bottomMargin = dp(8);
        div.setLayoutParams(divLp);
        div.setBackgroundColor(Color.parseColor("#E5E7EB"));
        calCard.addView(div);

        TextView tvFullDateCenter = new TextView(this);
        tvFullDateCenter.setGravity(Gravity.CENTER);
        tvFullDateCenter.setText("📅 " + fullDates[staffSelectedShiftDayIdx] + " (Chọn ngày khác)");
        tvFullDateCenter.setTextColor(Color.parseColor("#065F46"));
        tvFullDateCenter.setTextSize(13.5f);
        tvFullDateCenter.setTypeface(null, Typeface.BOLD);
        tvFullDateCenter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffShiftDatePicker();
            }
        });
        calCard.addView(tvFullDateCenter);

        containerDynamicBody.addView(calCard);

        // ==================== 2. DANH SÁCH THẺ CA TRỰC GỌN GÀNG (CHỈ HIỂN THỊ: CA LÀM + SỐ GIỜ LÀM + TÊN NGƯỜI LÀM CA ĐÓ) ====================
        int shownCards = 0;

        // Ca 1: Ca Sáng (06 -> 12)
        boolean isMyMorning = myName.equals(s.nvCaSang);
        if (!staffFilterOnlyMyShift || isMyMorning) {
            containerDynamicBody.addView(buildTimelineShiftCard(
                    activeDateKey,
                    staffSelectedShiftDayIdx,
                    0,
                    "06",
                    "12",
                    "#D1FAE5",
                    "#065F46",
                    "Ca Sáng",
                    "6 Giờ làm  •  06h00 – 12h00",
                    s.nvCaSang,
                    isMyMorning
            ));
            shownCards++;
        }

        // Ca 2: Ca Chiều (12 -> 17)
        boolean isMyAfternoon = myName.equals(s.nvCaChieu);
        if (!staffFilterOnlyMyShift || isMyAfternoon) {
            containerDynamicBody.addView(buildTimelineShiftCard(
                    activeDateKey,
                    staffSelectedShiftDayIdx,
                    1,
                    "12",
                    "17",
                    "#FEF3C7",
                    "#B45309",
                    "Ca Chiều",
                    "5 Giờ làm  •  12h00 – 17h00",
                    s.nvCaChieu,
                    isMyAfternoon
            ));
            shownCards++;
        }

        // Ca 3: Ca Tối (17 -> 22)
        boolean isMyEvening = myName.equals(s.nvCaToi);
        if (!staffFilterOnlyMyShift || isMyEvening) {
            containerDynamicBody.addView(buildTimelineShiftCard(
                    activeDateKey,
                    staffSelectedShiftDayIdx,
                    2,
                    "17",
                    "22",
                    "#CCFBF1",
                    "#0F766E",
                    "Ca Tối",
                    "5 Giờ làm  •  17h00 – 22h00",
                    s.nvCaToi,
                    isMyEvening
            ));
            shownCards++;
        }

        if (shownCards == 0) {
            LinearLayout emptyCard = createWhiteCard();
            TextView tvEmpty = new TextView(this);
            tvEmpty.setGravity(Gravity.CENTER);
            tvEmpty.setText("Nhân viên " + myName + " không có ca trực nào trong " + fullDates[staffSelectedShiftDayIdx] + ".");
            tvEmpty.setTextColor(Color.parseColor("#6B7280"));
            tvEmpty.setTextSize(14f);
            emptyCard.addView(tvEmpty);
            containerDynamicBody.addView(emptyCard);
        }

        // ==================== 3. DOANH THU CA HIỆN TẠI & NÚT KẾT CA CHUYỂN DỮ LIỆU QUA QUẢN LÝ ====================
        LinearLayout shiftRevCard = createWhiteCard();

        LinearLayout revTopRow = new LinearLayout(this);
        revTopRow.setOrientation(LinearLayout.HORIZONTAL);
        revTopRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvRevTitle = new TextView(this);
        tvRevTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvRevTitle.setText("💰 Doanh thu ca hiện tại");
        tvRevTitle.setTextColor(Color.parseColor("#065F46"));
        tvRevTitle.setTextSize(15.5f);
        tvRevTitle.setTypeface(null, Typeface.BOLD);
        revTopRow.addView(tvRevTitle);

        int currentShiftTotal = DataStore.getTongDoanhThuCaHienTai();
        revTopRow.addView(createStatusPill(
                currentShiftTotal > 0 ? "Chờ kết ca" : "Đã bàn giao Quản lý",
                currentShiftTotal > 0 ? "CHO_DUYET" : "DA_COC"));
        shiftRevCard.addView(revTopRow);

        shiftRevCard.addView(createKeyValueRow("Nhân viên trực ca", myName, false));
        shiftRevCard.addView(createKeyValueRow("Tiền cọc 30% duyệt trong ca", formatMoney(DataStore.caHienTaiCocQR), false));
        shiftRevCard.addView(createKeyValueRow("Tiền sân thu tại quầy trong ca", formatMoney(DataStore.caHienTaiTaiQuay), false));
        shiftRevCard.addView(createKeyValueRow("Tiền nước & phụ kiện trong ca", formatMoney(DataStore.caHienTaiDichVu), false));
        shiftRevCard.addView(createKeyValueRow("Tổng làm được trong ca", formatMoney(currentShiftTotal), true));

        TextView tvHandoverStatus = new TextView(this);
        tvHandoverStatus.setPadding(0, dp(4), 0, dp(4));
        tvHandoverStatus.setText("📌 " + DataStore.lichSuKetCaGanNhat);
        tvHandoverStatus.setTextColor(Color.parseColor("#6B7280"));
        tvHandoverStatus.setTextSize(12f);
        shiftRevCard.addView(tvHandoverStatus);

        AppCompatButton btnCloseShift = createPrimaryPillButton(
                currentShiftTotal > 0
                        ? ("✅ Kết ca & Bàn giao " + formatMoney(currentShiftTotal) + " qua Quản lý")
                        : "✅ Đã kết ca & Chuyển dữ liệu qua Quản lý");
        btnCloseShift.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffCloseShiftHandoverModal(myName);
            }
        });
        shiftRevCard.addView(btnCloseShift);
        containerDynamicBody.addView(shiftRevCard);
    }

    private void showStaffCloseShiftHandoverModal(final String staffName) {
        final int shiftTotal = DataStore.getTongDoanhThuCaHienTai();
        final int sCoc = DataStore.caHienTaiCocQR;
        final int sQuay = DataStore.caHienTaiTaiQuay;
        final int sDv = DataStore.caHienTaiDichVu;
        final int sOrders = DataStore.listHoaDonCaHienTai.size();

        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Kết ca & Bàn giao doanh thu"));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_input_field_14);
        box.setPadding(dp(14), dp(10), dp(14), dp(10));
        box.addView(createKeyValueRow("Nhân viên bàn giao", staffName, false));
        box.addView(createKeyValueRow("Số phiếu thu trong ca", sOrders + " hóa đơn", false));
        box.addView(createKeyValueRow("[1] Tiền cọc 30% VietQR", formatMoney(sCoc), false));
        box.addView(createKeyValueRow("[2] Tiền sân thu tại quầy", formatMoney(sQuay), false));
        box.addView(createKeyValueRow("[3] Nước & phụ kiện", formatMoney(sDv), false));
        box.addView(createKeyValueRow("TỔNG BÀN GIAO QUẢN LÝ", formatMoney(shiftTotal), true));
        root.addView(box);

        if (!DataStore.listHoaDonCaHienTai.isEmpty()) {
            root.addView(createFieldLabel("Các hóa đơn phát sinh trong ca sẽ chuyển sang Quản lý"));
            for (DataStore.HoaDonChiTiet hd : DataStore.listHoaDonCaHienTai) {
                root.addView(createKeyValueRow("• #" + hd.maHoaDon + " (" + hd.tenSan + ")",
                        formatMoney(hd.getTongThu()), false));
            }
        }

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnConfirm = createPrimaryPillButton("✅ Xác nhận Kết ca & Chốt sổ qua Quản lý");
        btnConfirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (shiftTotal <= 0 && DataStore.listHoaDonCaHienTai.isEmpty()) {
                    UiPopupHelper.showInfo(
                            DaviesArenaActivity.this,
                            "✅",
                            "ĐÃ BÀN GIAO DOANH THU",
                            "Ca trực đã được chốt sổ!",
                            "Toàn bộ doanh thu trong ca của bạn đã được bàn giao sang trang Quản lý (Tổng doanh thu ngày trên trang Quản lý hiện là "
                                    + formatMoney(DataStore.getTongDoanhThu()) + ")."
                    );
                    return;
                }
                int transferred = DataStore.chotKetCaChuyenAdmin(staffName, "Ca Trực");
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "📊",
                        "KẾT CA & BÀN GIAO THÀNH CÔNG",
                        "Đã chuyển " + formatMoney(transferred) + " sang Quản lý!",
                        "• Nhân viên chốt ca: " + staffName
                                + "\n• Số hóa đơn đã đẩy sang Admin: " + sOrders + " đơn"
                                + "\n• Tổng doanh thu ngày bên Quản lý đã cập nhật lên: " + formatMoney(DataStore.getTongDoanhThu()) + "."
                );
            }
        });
        root.addView(btnConfirm);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void shiftStaffWeekByDays(int deltaDays) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(staffShiftYear, staffShiftMonth - 1, staffShiftWeekMondayDay, 0, 0, 0);
        cal.add(java.util.Calendar.DAY_OF_MONTH, deltaDays);
        staffShiftYear = cal.get(java.util.Calendar.YEAR);
        staffShiftMonth = cal.get(java.util.Calendar.MONTH) + 1;
        staffShiftWeekMondayDay = cal.get(java.util.Calendar.DAY_OF_MONTH);
        renderScreen();
    }

    private void showStaffShiftDatePicker() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(staffShiftYear, staffShiftMonth - 1, staffShiftWeekMondayDay, 0, 0, 0);
        cal.add(java.util.Calendar.DAY_OF_MONTH, staffSelectedShiftDayIdx);

        DatePickerDialog dlg = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                java.util.Calendar picked = java.util.Calendar.getInstance();
                picked.set(year, month, dayOfMonth, 0, 0, 0);
                int dow = picked.get(java.util.Calendar.DAY_OF_WEEK); // SUNDAY=1, MONDAY=2..SATURDAY=7
                int mondayOffset = (dow == java.util.Calendar.SUNDAY) ? 6 : (dow - java.util.Calendar.MONDAY);
                staffSelectedShiftDayIdx = mondayOffset;

                picked.add(java.util.Calendar.DAY_OF_MONTH, -mondayOffset);
                staffShiftYear = picked.get(java.util.Calendar.YEAR);
                staffShiftMonth = picked.get(java.util.Calendar.MONTH) + 1;
                staffShiftWeekMondayDay = picked.get(java.util.Calendar.DAY_OF_MONTH);
                renderScreen();
            }
        }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH));
        dlg.show();
    }

    private View createCalendarDot(String hexColor) {
        View dot = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(5), dp(5));
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        dot.setLayoutParams(lp);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(hexColor));
        dot.setBackground(gd);
        return dot;
    }

    /**
     * Dựng thẻ Ca Trực tối giản, gọn gàng:
     * - Cột màu dọc bên trái: Giờ bắt đầu ở đỉnh + Đường kẻ dọc nét đứt ở giữa + Giờ kết thúc ở đáy
     * - Khối nội dung trắng bên phải chỉ gồm 3 dòng gọn gàng:
     *   1. Tên ca làm (Ca Sáng / Ca Chiều / Ca Tối)
     *   2. 🕒 Số giờ làm & Khung giờ
     *   3. 👤 Tên nhân viên trực ca đó
     */
    private View buildTimelineShiftCard(final String dateKey, final int dayIdx, final int shiftSlotIdx,
                                        final String startHourNum, final String endHourNum,
                                        final String stripBgHex, final String stripTextHex,
                                        final String shiftTitle, final String durationAndStartText,
                                        final String staffAssignedName, final boolean isMyShift) {
        final String checkInKey = dateKey + "_" + shiftSlotIdx;
        CardView cardWrap = new CardView(this);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        cardWrap.setLayoutParams(cardLp);
        cardWrap.setRadius(dp(14));
        cardWrap.setCardElevation(dp(2));
        cardWrap.setCardBackgroundColor(Color.WHITE);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Cột màu dọc bên trái (46dp) có đường kẻ nét đứt ở giữa
        LinearLayout leftStrip = new LinearLayout(this);
        leftStrip.setOrientation(LinearLayout.VERTICAL);
        leftStrip.setGravity(Gravity.CENTER_HORIZONTAL);
        leftStrip.setLayoutParams(new LinearLayout.LayoutParams(
                dp(46), ViewGroup.LayoutParams.MATCH_PARENT));
        leftStrip.setBackgroundColor(Color.parseColor(stripBgHex));
        leftStrip.setPadding(0, dp(10), 0, dp(10));

        TextView tvStart = new TextView(this);
        tvStart.setGravity(Gravity.CENTER);
        tvStart.setText(startHourNum);
        tvStart.setTextColor(Color.parseColor(stripTextHex));
        tvStart.setTextSize(14f);
        tvStart.setTypeface(null, Typeface.BOLD);
        leftStrip.addView(tvStart);

        // Đường kẻ dọc nét đứt co giãn ở giữa
        View dashedLineView = new View(this) {
            private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            {
                dashPaint.setColor(Color.parseColor(stripTextHex));
                dashPaint.setStyle(Paint.Style.STROKE);
                dashPaint.setStrokeWidth(dp(1));
                dashPaint.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(3)}, 0));
            }

            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float cx = getWidth() / 2f;
                canvas.drawLine(cx, dp(2), cx, getHeight() - dp(2), dashPaint);
            }
        };
        LinearLayout.LayoutParams dashLp = new LinearLayout.LayoutParams(dp(12), 0, 1f);
        dashLp.topMargin = dp(2);
        dashLp.bottomMargin = dp(2);
        dashedLineView.setLayoutParams(dashLp);
        leftStrip.addView(dashedLineView);

        TextView tvEnd = new TextView(this);
        tvEnd.setGravity(Gravity.CENTER);
        tvEnd.setText(endHourNum);
        tvEnd.setTextColor(Color.parseColor(stripTextHex));
        tvEnd.setTextSize(14f);
        tvEnd.setTypeface(null, Typeface.BOLD);
        leftStrip.addView(tvEnd);

        row.addView(leftStrip);

        // 2. Cột nội dung bên phải (Chỉ 3 dòng: Ca làm + Số giờ làm + Tên người làm)
        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        rightCol.setPadding(dp(14), dp(11), dp(14), dp(11));

        // Dòng 1: Tên ca làm + Badge "Ca của bạn" / "Đã nhận ca"
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvTitle.setText(shiftTitle);
        tvTitle.setTextColor(Color.parseColor("#111827"));
        tvTitle.setTextSize(15.5f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        titleRow.addView(tvTitle);

        boolean checkedIn = staffCheckedInShiftKeys.contains(checkInKey);
        if (checkedIn) {
            titleRow.addView(createStatusPill("✓ Đã nhận ca", "DA_COC"));
        } else if (isMyShift) {
            titleRow.addView(createStatusPill("Ca của bạn", "DA_COC"));
        }
        rightCol.addView(titleRow);

        // Dòng 2: 🕒 Số giờ làm & khung giờ
        rightCol.addView(createTimelineInfoLine("🕒", durationAndStartText, "#4B5563", false));

        // Dòng 3: 👤 Tên người làm ca đó
        rightCol.addView(createTimelineInfoLine("👤", staffAssignedName,
                isMyShift ? "#065F46" : "#1F2937", true));

        row.addView(rightCol);
        cardWrap.addView(row);

        // Chạm vào thẻ ca trực -> mở Modal Điểm danh nhận ca
        cardWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffShiftActionModal(dateKey, dayIdx, shiftSlotIdx, shiftTitle, durationAndStartText, staffAssignedName);
            }
        });

        return cardWrap;
    }

    private LinearLayout createTimelineInfoLine(String icon, String text, String textColorHex, boolean boldText) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(5), 0, 0);

        TextView tvIcon = new TextView(this);
        tvIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(24), ViewGroup.LayoutParams.WRAP_CONTENT));
        tvIcon.setText(icon);
        tvIcon.setTextSize(13f);
        line.addView(tvIcon);

        TextView tvText = new TextView(this);
        tvText.setText(text);
        tvText.setTextColor(Color.parseColor(textColorHex));
        tvText.setTextSize(13.5f);
        if (boldText) {
            tvText.setTypeface(null, Typeface.BOLD);
        }
        line.addView(tvText);
        return line;
    }

    private void showStaffShiftActionModal(final String dateKey, final int dayIdx, final int shiftSlotIdx,
                                           final String shiftTitle, final String durationText,
                                           final String assignedStaff) {
        final DataStore.ShiftDaySchedule daySched = DataStore.listLichPhanCa.get(dayIdx);
        final String checkInKey = dateKey + "_" + shiftSlotIdx;
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Chi tiết " + shiftTitle + " • " + daySched.tenThuDayDu));

        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackgroundResource(R.drawable.bg_input_field_14);
        infoBox.setPadding(dp(14), dp(10), dp(14), dp(10));
        infoBox.addView(createKeyValueRow("Ngày trực", daySched.tenThuDayDu + ", " + dateKey, false));
        infoBox.addView(createKeyValueRow("Ca làm việc", shiftTitle, false));
        infoBox.addView(createKeyValueRow("Số giờ làm", durationText, false));
        infoBox.addView(createKeyValueRow("Nhân viên trực", assignedStaff, true));
        infoBox.addView(createKeyValueRow("Trạng thái",
                staffCheckedInShiftKeys.contains(checkInKey) ? "Đã nhận ca" : "Chưa điểm danh", false));
        root.addView(infoBox);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        boolean alreadyChecked = staffCheckedInShiftKeys.contains(checkInKey);
        AppCompatButton btnCheckIn = createPrimaryPillButton(
                alreadyChecked ? "✅ Đã điểm danh nhận ca này" : "🕒 Điểm danh nhận ca trực");
        btnCheckIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                staffCheckedInShiftKeys.add(checkInKey);
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "✅",
                        "ĐIỂM DANH CA TRỰC",
                        "Đã nhận " + shiftTitle + " (" + dateKey + ")!",
                        "Nhân viên " + assignedStaff + " đã xác nhận nhận " + shiftTitle + " (" + durationText + ")."
                );
            }
        });
        root.addView(btnCheckIn);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    /**
     * Tab 3 Nhân viên: Điểm uy tín của tài khoản nhân viên đang đăng nhập (hungnv / maitran / namle)
     */
    private void renderStaffReputationTab() {
        NhanVienUyTin currentStaff = DataStore.listNhanVien.get(selectedStaffIndex);
        tvHeaderTitle.setText("Điểm uy tín của tôi");
        tvHeaderSub.setText(currentStaff.getHoTen() + " • " + currentStaff.getChucVu());
        tvHeaderGlass.setVisibility(View.GONE);

        LinearLayout scoreCard = createWhiteCard();
        scoreCard.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView tvStaffIdentity = new TextView(this);
        tvStaffIdentity.setGravity(Gravity.CENTER);
        tvStaffIdentity.setText("🧑‍💼 " + currentStaff.getHoTen());
        tvStaffIdentity.setTextColor(Color.parseColor("#111827"));
        tvStaffIdentity.setTextSize(17f);
        tvStaffIdentity.setTypeface(null, Typeface.BOLD);
        scoreCard.addView(tvStaffIdentity);

        TextView tvBigScore = new TextView(this);
        tvBigScore.setGravity(Gravity.CENTER);
        tvBigScore.setText(String.format(Locale.getDefault(), "%.1f / 5.0 ⭐", currentStaff.getDiemTrungBinh()));
        tvBigScore.setTextColor(Color.parseColor("#065F46"));
        tvBigScore.setTextSize(34f);
        tvBigScore.setTypeface(null, Typeface.BOLD);
        tvBigScore.setPadding(0, dp(8), 0, dp(2));
        scoreCard.addView(tvBigScore);

        TextView tvCount = new TextView(this);
        tvCount.setGravity(Gravity.CENTER);
        tvCount.setText(currentStaff.getSoLuotDanhGia() + " lượt đánh giá từ khách hàng");
        tvCount.setTextColor(Color.parseColor("#6B7280"));
        tvCount.setTextSize(13f);
        scoreCard.addView(tvCount);

        containerDynamicBody.addView(scoreCard);
        containerDynamicBody.addView(createSectionHeading("Lời khen & góp ý dành cho bạn"));

        for (DataStore.ReviewItem r : DataStore.listReview) {
            if (r.staffIndex == selectedStaffIndex) {
                containerDynamicBody.addView(buildReviewCardView(r, false));
            }
        }
    }

    // ==================== ROLE 3: CHỦ SÂN / ADMIN ====================

    /**
     * Tab 0 Admin: Quản lý Doanh thu & Chi tiết hóa đơn từ đầu tháng (01/11/2026 -> 30/11/2026)
     */
    private void renderAdminRevenueTab() {
        final DataStore.DailyRevenueRecord activeDay = DataStore.getRevenueRecordForDate(
                adminSelectedDay, adminSelectedMonth, adminSelectedYear);

        final int dispCocQR = activeDay.tienCocQR;
        final int dispTaiQuay = activeDay.tienTaiQuay;
        final int dispDichVu = activeDay.tienDichVu;
        final int dispDonDone = activeDay.soDonHoanThanh;
        final ArrayList<DataStore.HoaDonChiTiet> dispInvoices = activeDay.danhSachHoaDon;
        final int totalRev = dispCocQR + dispTaiQuay + dispDichVu;

        tvHeaderTitle.setText("Tổng quan doanh thu");
        tvHeaderSub.setText("Ngày " + activeDay.thu + ", " + activeDay.ngayDayDu + " • Dữ liệu cả tháng");
        tvHeaderGlass.setVisibility(View.GONE);

        // ==================== 1. THANH CHỌN NGÀY RÕ RÀNG (01/11/2026 -> 30/11/2026) ====================
        LinearLayout dateNavCard = createWhiteCard();
        dateNavCard.setPadding(dp(12), dp(12), dp(12), dp(12));

        LinearLayout navTopRow = new LinearLayout(this);
        navTopRow.setOrientation(LinearLayout.HORIZONTAL);
        navTopRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView btnPrevDay = new TextView(this);
        btnPrevDay.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        btnPrevDay.setBackgroundResource(R.drawable.bg_input_field_14);
        btnPrevDay.setGravity(Gravity.CENTER);
        btnPrevDay.setText("◀");
        btnPrevDay.setTextColor(Color.parseColor("#065F46"));
        btnPrevDay.setTextSize(15f);
        btnPrevDay.setTypeface(null, Typeface.BOLD);
        btnPrevDay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (adminSelectedDay > 1) {
                    adminSelectedDay--;
                } else {
                    adminSelectedDay = 30;
                }
                renderScreen();
            }
        });
        navTopRow.addView(btnPrevDay);

        TextView tvCenterDate = new TextView(this);
        LinearLayout.LayoutParams centerDateLp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        centerDateLp.leftMargin = dp(8);
        centerDateLp.rightMargin = dp(8);
        tvCenterDate.setLayoutParams(centerDateLp);
        tvCenterDate.setBackgroundResource(R.drawable.bg_note_mint);
        tvCenterDate.setGravity(Gravity.CENTER);
        tvCenterDate.setText("📅 " + activeDay.thu + ", Ngày " + activeDay.ngayDayDu + " (Chọn lịch)");
        tvCenterDate.setTextColor(Color.parseColor("#065F46"));
        tvCenterDate.setTextSize(13.5f);
        tvCenterDate.setTypeface(null, Typeface.BOLD);
        tvCenterDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAdminDatePicker();
            }
        });
        navTopRow.addView(tvCenterDate);

        TextView btnNextDay = new TextView(this);
        btnNextDay.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        btnNextDay.setBackgroundResource(R.drawable.bg_input_field_14);
        btnNextDay.setGravity(Gravity.CENTER);
        btnNextDay.setText("▶");
        btnNextDay.setTextColor(Color.parseColor("#065F46"));
        btnNextDay.setTextSize(15f);
        btnNextDay.setTypeface(null, Typeface.BOLD);
        btnNextDay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (adminSelectedDay < 30) {
                    adminSelectedDay++;
                } else {
                    adminSelectedDay = 1;
                }
                renderScreen();
            }
        });
        navTopRow.addView(btnNextDay);
        dateNavCard.addView(navTopRow);
        containerDynamicBody.addView(dateNavCard);

        // ==================== 2. THẺ HERO TỔNG DOANH THU & 4 Ô KPI ====================
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackgroundResource(R.drawable.bg_card_dark_emerald);
        heroCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.bottomMargin = dp(12);
        heroCard.setLayoutParams(heroLp);

        TextView tvHeroSub = new TextView(this);
        tvHeroSub.setText("Tổng doanh thu • " + activeDay.thu + ", " + activeDay.ngayDayDu);
        tvHeroSub.setTextColor(Color.parseColor("#D1FAE5"));
        tvHeroSub.setTextSize(12.5f);
        heroCard.addView(tvHeroSub);

        TextView tvHeroTotal = new TextView(this);
        tvHeroTotal.setText(formatMoney(totalRev));
        tvHeroTotal.setTextColor(Color.WHITE);
        tvHeroTotal.setTextSize(28f);
        tvHeroTotal.setTypeface(null, Typeface.BOLD);
        tvHeroTotal.setPadding(0, dp(2), 0, 0);
        heroCard.addView(tvHeroTotal);

        TextView tvShiftHandoverInfo = new TextView(this);
        tvShiftHandoverInfo.setPadding(0, dp(4), 0, 0);
        int unclosedShiftRev = DataStore.getTongDoanhThuCaHienTai();
        tvShiftHandoverInfo.setText(unclosedShiftRev > 0
                ? ("⏳ Ca trực đang giữ tạm tại quầy: " + formatMoney(unclosedShiftRev) + " (Chờ nhân viên Kết ca)")
                : ("✅ " + DataStore.lichSuKetCaGanNhat));
        tvShiftHandoverInfo.setTextColor(Color.parseColor("#A7F3D0"));
        tvShiftHandoverInfo.setTextSize(11.5f);
        tvShiftHandoverInfo.setTypeface(null, Typeface.BOLD);
        heroCard.addView(tvShiftHandoverInfo);

        heroCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAdminRevenueDetailModal();
            }
        });
        containerDynamicBody.addView(heroCard);

        // Lưới 2x2: Tiền cọc 30% qua QR | Tiền thu tại quầy | Bán nước/phụ kiện | Số đơn hoàn thành
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(10);
        row1.setLayoutParams(rowLp);

        row1.addView(createKpiMiniCard("Tiền cọc 30% qua QR", formatMoney(dispCocQR), true));
        row1.addView(createKpiMiniCard("Tiền thu tại quầy", formatMoney(dispTaiQuay), false));
        containerDynamicBody.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setLayoutParams(rowLp);

        row2.addView(createKpiMiniCard("Bán nước/phụ kiện", formatMoney(dispDichVu), true));
        row2.addView(createKpiMiniCard("Số đơn hoàn thành", String.valueOf(dispDonDone), false));
        containerDynamicBody.addView(row2);

        // ==================== 3. BIỂU ĐỒ 7 NGÀY HIỂN THỊ RÕ THỨ + NGÀY/THÁNG ====================
        if (adminSelectedDay < adminChartEndDay - 6 || adminSelectedDay > adminChartEndDay) {
            adminChartEndDay = Math.min(30, Math.max(7, adminSelectedDay));
        }
        int endDay = adminChartEndDay;
        int startDay = endDay - 6;
        containerDynamicBody.addView(createSectionHeading(
                String.format(Locale.US, "Doanh thu theo ngày (%02d/%02d – %02d/%02d • nghìn đồng)",
                        startDay, adminSelectedMonth, endDay, adminSelectedMonth)));

        LinearLayout chartCard = createWhiteCard();
        LinearLayout barContainer = new LinearLayout(this);
        barContainer.setOrientation(LinearLayout.HORIZONTAL);
        barContainer.setGravity(Gravity.BOTTOM);
        barContainer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(164)));

        int maxVal = 1250;
        for (int d = startDay; d <= endDay; d++) {
            DataStore.DailyRevenueRecord r = DataStore.getRevenueRecordForDate(d, adminSelectedMonth, adminSelectedYear);
            int k = r.getTongDoanhThu() / 1000;
            if (k > maxVal) maxVal = k;
        }

        for (int d = startDay; d <= endDay; d++) {
            final int chosenDay = d;
            final DataStore.DailyRevenueRecord rec = DataStore.getRevenueRecordForDate(d, adminSelectedMonth, adminSelectedYear);
            int valK = rec.getTongDoanhThu() / 1000;
            boolean isSelectedBar = (d == adminSelectedDay);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (d < endDay) colLp.rightMargin = dp(5);
            col.setLayoutParams(colLp);

            TextView tvValTop = new TextView(this);
            tvValTop.setGravity(Gravity.CENTER);
            tvValTop.setText(String.valueOf(valK));
            tvValTop.setTextColor(isSelectedBar ? Color.parseColor("#D97706") : Color.parseColor("#065F46"));
            tvValTop.setTextSize(10f);
            tvValTop.setTypeface(null, Typeface.BOLD);
            tvValTop.setPadding(0, 0, 0, dp(3));
            col.addView(tvValTop);

            int barHeightDp = Math.max(20, (int) ((valK * 92f) / maxVal));
            View bar = new View(this);
            bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(barHeightDp)));
            bar.setBackgroundResource(isSelectedBar ? R.drawable.bg_court_booked : R.drawable.bg_court_free);
            col.addView(bar);

            TextView tvDay = new TextView(this);
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setText(rec.thu);
            tvDay.setTextColor(isSelectedBar ? Color.parseColor("#92400E") : Color.parseColor("#1F2937"));
            tvDay.setTextSize(11f);
            tvDay.setTypeface(null, Typeface.BOLD);
            tvDay.setPadding(0, dp(4), 0, 0);
            col.addView(tvDay);

            TextView tvDateShort = new TextView(this);
            tvDateShort.setGravity(Gravity.CENTER);
            tvDateShort.setText(rec.ngayNgan);
            tvDateShort.setTextColor(isSelectedBar ? Color.parseColor("#D97706") : Color.parseColor("#6B7280"));
            tvDateShort.setTextSize(9.5f);
            tvDateShort.setTypeface(null, isSelectedBar ? Typeface.BOLD : Typeface.NORMAL);
            col.addView(tvDateShort);

            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    adminSelectedDay = chosenDay;
                    pendingScrollToInvoices = true;
                    renderScreen();
                    Toast.makeText(DaviesArenaActivity.this,
                            "Chi tiết hóa đơn " + rec.thu + " (" + rec.ngayDayDu + "): " + formatMoney(rec.getTongDoanhThu()),
                            Toast.LENGTH_SHORT).show();
                }
            });

            barContainer.addView(col);
        }
        chartCard.addView(barContainer);
        containerDynamicBody.addView(chartCard);

        // ==================== 4. CHI TIẾT HÓA ĐƠN TRONG NGÀY ĐANG CHỌN ====================
        final TextView tvInvoiceHeading = createSectionHeading(
                "Chi tiết hóa đơn ngày " + activeDay.ngayDayDu + " (" + dispInvoices.size() + " đơn)");
        containerDynamicBody.addView(tvInvoiceHeading);

        if (pendingScrollToInvoices && scrollMainContent != null) {
            pendingScrollToInvoices = false;
            scrollMainContent.post(new Runnable() {
                @Override
                public void run() {
                    scrollMainContent.smoothScrollTo(0, tvInvoiceHeading.getTop());
                }
            });
        }

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams filterLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        filterLp.bottomMargin = dp(10);
        filterRow.setLayoutParams(filterLp);

        filterRow.addView(createQuickFilterChip("Tất cả", "ALL".equals(adminInvoiceFilter), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminInvoiceFilter = "ALL";
                renderScreen();
            }
        }));
        filterRow.addView(createQuickFilterChip("Cọc QR", "COC_QR".equals(adminInvoiceFilter), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminInvoiceFilter = "COC_QR";
                renderScreen();
            }
        }));
        filterRow.addView(createQuickFilterChip("Tại quầy", "TAI_QUAY".equals(adminInvoiceFilter), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminInvoiceFilter = "TAI_QUAY";
                renderScreen();
            }
        }));
        filterRow.addView(createQuickFilterChip("Có gọi nước", "DICH_VU".equals(adminInvoiceFilter), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminInvoiceFilter = "DICH_VU";
                renderScreen();
            }
        }));
        containerDynamicBody.addView(filterRow);

        int shownCount = 0;
        for (final DataStore.HoaDonChiTiet hd : dispInvoices) {
            if ("COC_QR".equals(adminInvoiceFilter) && hd.tienCocQR <= 0) continue;
            if ("TAI_QUAY".equals(adminInvoiceFilter) && hd.tienThuTaiQuay <= 0) continue;
            if ("DICH_VU".equals(adminInvoiceFilter) && hd.tienDichVu <= 0) continue;
            shownCount++;

            LinearLayout invCard = createWhiteCard();

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvCodeAndCourt = new TextView(this);
            tvCodeAndCourt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvCodeAndCourt.setText("#" + hd.maHoaDon + " • " + hd.tenSan);
            tvCodeAndCourt.setTextColor(Color.parseColor("#065F46"));
            tvCodeAndCourt.setTextSize(15f);
            tvCodeAndCourt.setTypeface(null, Typeface.BOLD);
            topRow.addView(tvCodeAndCourt);

            topRow.addView(createStatusPill(
                    "HOAN_THANH".equals(hd.trangThai) ? "Đã tất toán" : "Đã cọc 30%",
                    hd.trangThai));
            invCard.addView(topRow);

            TextView tvTimeAndCustomer = new TextView(this);
            tvTimeAndCustomer.setText("🕒 " + hd.ngay + " • " + hd.khungGio
                    + "\n👤 Khách: " + hd.tenKhach + " (" + hd.sdtKhach + ") • Thu ngân: " + hd.nhanVienThu);
            tvTimeAndCustomer.setTextColor(Color.parseColor("#4B5563"));
            tvTimeAndCustomer.setTextSize(12.2f);
            tvTimeAndCustomer.setPadding(0, dp(4), 0, dp(6));
            invCard.addView(tvTimeAndCustomer);

            LinearLayout moneyBox = new LinearLayout(this);
            moneyBox.setOrientation(LinearLayout.VERTICAL);
            moneyBox.setBackgroundResource(R.drawable.bg_input_field_14);
            moneyBox.setPadding(dp(12), dp(8), dp(12), dp(8));

            moneyBox.addView(createKeyValueRow("• Tiền cọc 30% qua VietQR", formatMoney(hd.tienCocQR), false));
            moneyBox.addView(createKeyValueRow("• Tiền sân thu thêm tại quầy", formatMoney(hd.tienThuTaiQuay), false));
            moneyBox.addView(createKeyValueRow("• Nước & phụ kiện (" + hd.chiTietDichVu + ")", formatMoney(hd.tienDichVu), false));
            moneyBox.addView(createKeyValueRow("TỔNG THU ĐƠN NÀY", formatMoney(hd.getTongThu()), true));
            invCard.addView(moneyBox);

            invCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAdminInvoiceReceiptModal(hd);
                }
            });

            containerDynamicBody.addView(invCard);
        }

        if (shownCount == 0) {
            LinearLayout emptyCard = createWhiteCard();
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("Không có hóa đơn nào khớp với bộ lọc hiện tại.");
            tvEmpty.setTextColor(Color.parseColor("#6B7280"));
            tvEmpty.setTextSize(13.5f);
            emptyCard.addView(tvEmpty);
            containerDynamicBody.addView(emptyCard);
        }
    }

    /**
     * Tab 1 Admin: Bảng xếp hạng nhân viên + Xếp ca làm việc cho nhân viên
     */
    private void renderAdminLeaderboardTab() {
        tvHeaderTitle.setText(adminStaffSubTab == 0 ? "Bảng xếp hạng" : "Xếp ca nhân viên");
        tvHeaderSub.setText(adminStaffSubTab == 0
                ? "Nhân viên theo số sao trung bình"
                : "Phân công Ca Sáng • Ca Chiều • Ca Tối");
        tvHeaderGlass.setVisibility(View.GONE);

        // Thanh chuyển đổi 2 chế độ: [🏆 Bảng xếp hạng] | [📅 Xếp ca nhân viên]
        LinearLayout switchCard = createWhiteCard();
        switchCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);

        switchRow.addView(createQuickFilterChip("🏆 Bảng xếp hạng", adminStaffSubTab == 0, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminStaffSubTab = 0;
                renderScreen();
            }
        }));
        switchRow.addView(createQuickFilterChip("📅 Xếp ca nhân viên", adminStaffSubTab == 1, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminStaffSubTab = 1;
                renderScreen();
            }
        }));
        switchCard.addView(switchRow);
        containerDynamicBody.addView(switchCard);

        if (adminStaffSubTab == 1) {
            renderAdminShiftScheduleSection();
            return;
        }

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
            LinearLayout card = createWhiteCard();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvMedal = new TextView(this);
            tvMedal.setText(i < 3 ? medals[i] : "🏅");
            tvMedal.setTextSize(24f);
            tvMedal.setPadding(0, 0, dp(10), 0);
            row.addView(tvMedal);

            LinearLayout infoCol = new LinearLayout(this);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvRankName = new TextView(this);
            tvRankName.setText("Hạng " + rank + ": " + nv.getHoTen());
            tvRankName.setTextColor(Color.parseColor("#1F2937"));
            tvRankName.setTextSize(15f);
            tvRankName.setTypeface(null, Typeface.BOLD);
            infoCol.addView(tvRankName);

            TextView tvVotes = new TextView(this);
            tvVotes.setText(nv.getSoLuotDanhGia() + " lượt đánh giá • " + nv.getChucVu());
            tvVotes.setTextColor(Color.parseColor("#6B7280"));
            tvVotes.setTextSize(12f);
            infoCol.addView(tvVotes);
            row.addView(infoCol);

            TextView tvAvg = new TextView(this);
            tvAvg.setText(String.format(Locale.getDefault(), "%.1f ⭐", nv.getDiemTrungBinh()));
            tvAvg.setTextColor(Color.parseColor("#065F46"));
            tvAvg.setTextSize(18f);
            tvAvg.setTypeface(null, Typeface.BOLD);
            row.addView(tvAvg);

            card.addView(row);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAdminStaffKpiModal(nv, rank);
                }
            });
            containerDynamicBody.addView(card);
        }

        containerDynamicBody.addView(createSectionHeading("Lịch sử đánh giá khách hàng"));
        for (DataStore.ReviewItem r : DataStore.listReview) {
            containerDynamicBody.addView(buildReviewCardView(r, true));
        }
    }

    /**
     * Giao diện Xếp ca làm việc cho nhân viên (Ca Sáng, Ca Chiều, Ca Tối từ Thứ 2 -> Chủ Nhật)
     */
    private void renderAdminShiftScheduleSection() {
        DataStore.initIfEmpty();
        final DataStore.ShiftDaySchedule currentShiftDay = DataStore.listLichPhanCa.get(adminSelectedShiftDayIdx);

        // 1. Dãy chọn thứ trong tuần: T2 | T3 | T4 | T5 | T6 | T7 | CN
        LinearLayout daySelectorCard = createWhiteCard();
        daySelectorCard.addView(createFieldLabel("Chọn ngày trong tuần để phân ca"));

        LinearLayout daysRow = new LinearLayout(this);
        daysRow.setOrientation(LinearLayout.HORIZONTAL);
        daysRow.setPadding(0, dp(4), 0, 0);

        for (int i = 0; i < DataStore.listLichPhanCa.size(); i++) {
            final int idx = i;
            DataStore.ShiftDaySchedule s = DataStore.listLichPhanCa.get(i);
            boolean active = (i == adminSelectedShiftDayIdx);

            TextView tvDayPill = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            if (i < 6) lp.rightMargin = dp(5);
            tvDayPill.setLayoutParams(lp);
            tvDayPill.setGravity(Gravity.CENTER);
            tvDayPill.setBackgroundResource(active ? R.drawable.bg_pill_teal : R.drawable.bg_input_field_14);
            tvDayPill.setText(s.thu);
            tvDayPill.setTextColor(active ? Color.WHITE : Color.parseColor("#065F46"));
            tvDayPill.setTextSize(12f);
            tvDayPill.setTypeface(null, Typeface.BOLD);
            tvDayPill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    adminSelectedShiftDayIdx = idx;
                    renderScreen();
                }
            });
            daysRow.addView(tvDayPill);
        }
        daySelectorCard.addView(daysRow);
        containerDynamicBody.addView(daySelectorCard);

        // 2. Thẻ phân công 3 Ca trực (Ca Sáng, Ca Chiều, Ca Tối) cho ngày đang chọn
        LinearLayout assignCard = createWhiteCard();

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvTitle.setText("📅 Phân ca: " + currentShiftDay.tenThuDayDu + " (" + currentShiftDay.thu + ")");
        tvTitle.setTextColor(Color.parseColor("#065F46"));
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        headerRow.addView(tvTitle);

        headerRow.addView(createStatusPill("3 Ca / Ngày", "DA_COC"));
        assignCard.addView(headerRow);

        final ArrayList<String> staffNames = new ArrayList<>();
        for (NhanVienUyTin nv : DataStore.listNhanVien) {
            staffNames.add(nv.getHoTen());
        }

        int idxSang = Math.max(0, staffNames.indexOf(currentShiftDay.nvCaSang));
        int idxChieu = Math.max(0, staffNames.indexOf(currentShiftDay.nvCaChieu));
        int idxToi = Math.max(0, staffNames.indexOf(currentShiftDay.nvCaToi));

        final int[] chosenSang = {idxSang};
        final int[] chosenChieu = {idxChieu};
        final int[] chosenToi = {idxToi};

        assignCard.addView(createFieldLabel("🌅 Ca Sáng (06:00 – 12:00)"));
        Spinner spSang = createStyledSpinner(staffNames, idxSang, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                chosenSang[0] = position;
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        assignCard.addView(spSang);

        assignCard.addView(createFieldLabel("☀️ Ca Chiều (12:00 – 17:00)"));
        Spinner spChieu = createStyledSpinner(staffNames, idxChieu, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                chosenChieu[0] = position;
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        assignCard.addView(spChieu);

        assignCard.addView(createFieldLabel("🌙 Ca Tối (17:00 – 22:00)"));
        Spinner spToi = createStyledSpinner(staffNames, idxToi, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                chosenToi[0] = position;
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        assignCard.addView(spToi);

        AppCompatButton btnSaveShift = createPrimaryPillButton("💾 Lưu lịch phân ca " + currentShiftDay.tenThuDayDu);
        btnSaveShift.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String nvS = staffNames.get(chosenSang[0]);
                String nvC = staffNames.get(chosenChieu[0]);
                String nvT = staffNames.get(chosenToi[0]);

                currentShiftDay.nvCaSang = nvS;
                currentShiftDay.nvCaChieu = nvC;
                currentShiftDay.nvCaToi = nvT;
                currentShiftDay.ghiChuCa = "";

                for (NhanVienUyTin nv : DataStore.listNhanVien) {
                    if (nv.getHoTen().equals(nvS)) {
                        nv.setChucVu("Ca Sáng (" + currentShiftDay.thu + ")");
                    } else if (nv.getHoTen().equals(nvC)) {
                        nv.setChucVu("Ca Chiều (" + currentShiftDay.thu + ")");
                    } else if (nv.getHoTen().equals(nvT)) {
                        nv.setChucVu("Ca Tối (" + currentShiftDay.thu + ")");
                    }
                }

                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "📅",
                        "PHÂN CA NHÂN VIÊN",
                        "Đã lưu lịch phân ca " + currentShiftDay.tenThuDayDu + "!",
                        "• Ca Sáng (06:00 – 12:00): " + nvS + "\n"
                                + "• Ca Chiều (12:00 – 17:00): " + nvC + "\n"
                                + "• Ca Tối (17:00 – 22:00): " + nvT
                );
            }
        });
        assignCard.addView(btnSaveShift);
        containerDynamicBody.addView(assignCard);

        // 3. Bảng tổng hợp lịch phân ca cả tuần (T2 -> CN)
        containerDynamicBody.addView(createSectionHeading("Bảng tổng hợp lịch phân ca cả tuần (T2 – CN)"));
        for (int i = 0; i < DataStore.listLichPhanCa.size(); i++) {
            final int dayIdx = i;
            DataStore.ShiftDaySchedule s = DataStore.listLichPhanCa.get(i);
            LinearLayout sumCard = createWhiteCard();

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvDayTitle = new TextView(this);
            tvDayTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvDayTitle.setText(s.tenThuDayDu + " (" + s.thu + ")");
            tvDayTitle.setTextColor(Color.parseColor("#065F46"));
            tvDayTitle.setTextSize(15f);
            tvDayTitle.setTypeface(null, Typeface.BOLD);
            top.addView(tvDayTitle);

            top.addView(createStatusPill(i == adminSelectedShiftDayIdx ? "Đang chọn" : "Chạm để sửa",
                    i == adminSelectedShiftDayIdx ? "DA_COC" : "HOAN_THANH"));
            sumCard.addView(top);

            sumCard.addView(createKeyValueRow("🌅 Ca Sáng (06:00 – 12:00)", s.nvCaSang, false));
            sumCard.addView(createKeyValueRow("☀️ Ca Chiều (12:00 – 17:00)", s.nvCaChieu, false));
            sumCard.addView(createKeyValueRow("🌙 Ca Tối (17:00 – 22:00)", s.nvCaToi, false));

            sumCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    adminSelectedShiftDayIdx = dayIdx;
                    renderScreen();
                }
            });

            containerDynamicBody.addView(sumCard);
        }
    }

    /**
     * Tab 2 Admin: Quản lý sân & giá (Giống hệt Ảnh 11 + Lưu giá SQL Server + Bảo trì + Modal Thêm sân)
     */
    private void renderAdminCourtsAndPriceTab() {
        tvHeaderTitle.setText("Quản lý sân & giá");
        tvHeaderSub.setText("Thêm sân, đổi giá, bảo trì");
        tvHeaderGlass.setVisibility(View.GONE);

        for (final SanCauLong c : DataStore.listSan) {
            LinearLayout card = createWhiteCard();

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvName = new TextView(this);
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvName.setText(c.getTenSan());
            tvName.setTextColor(Color.parseColor("#1F2937"));
            tvName.setTextSize(16f);
            tvName.setTypeface(null, Typeface.BOLD);
            topRow.addView(tvName);

            topRow.addView(createStatusPill(getCourtStatusLabel(c.getTrangThai()), c.getTrangThai()));
            card.addView(topRow);

            card.addView(createFieldLabel("Giá thuê mỗi giờ (VNĐ)"));

            LinearLayout priceRow = new LinearLayout(this);
            priceRow.setOrientation(LinearLayout.HORIZONTAL);
            priceRow.setGravity(Gravity.CENTER_VERTICAL);

            final EditText edtPrice = createEditableNumberBox(String.valueOf(c.getGiaMoiGio()));
            LinearLayout.LayoutParams edtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            edtLp.rightMargin = dp(8);
            edtPrice.setLayoutParams(edtLp);
            edtPrice.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    String val = s.toString().trim();
                    if (!val.isEmpty()) {
                        try {
                            c.setGiaMoiGio(Integer.parseInt(val));
                        } catch (NumberFormatException ignored) {}
                    }
                }
            });
            priceRow.addView(edtPrice);

            TextView btnSavePrice = new TextView(this);
            btnSavePrice.setBackgroundResource(R.drawable.bg_pill_teal);
            btnSavePrice.setPadding(dp(14), dp(10), dp(14), dp(10));
            btnSavePrice.setText("Lưu giá");
            btnSavePrice.setTextColor(Color.WHITE);
            btnSavePrice.setTextSize(12.5f);
            btnSavePrice.setTypeface(null, Typeface.BOLD);
            btnSavePrice.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String val = edtPrice.getText().toString().trim();
                    if (val.isEmpty()) {
                        UiPopupHelper.showWarning(DaviesArenaActivity.this, "Chưa nhập giá thuê", "Vui lòng nhập mức giá thuê mỗi giờ hợp lệ cho " + c.getTenSan() + "!");
                        return;
                    }
                    try {
                        int newPrice = Integer.parseInt(val);
                        c.setGiaMoiGio(newPrice);
                        sqlHelper.updateCourtAsync(c.getId(), newPrice, c.getTrangThai());
                        UiPopupHelper.showSuccessWithIcon(
                                DaviesArenaActivity.this,
                                "💾",
                                "ĐỒNG BỘ SQL SERVER",
                                "Lưu giá sân thành công!",
                                "Giá thuê của " + c.getTenSan() + " đã được cập nhật thành " + formatMoney(newPrice)
                                        + "/giờ và đồng bộ vào bảng SAN_CAU_LONG."
                        );
                    } catch (NumberFormatException e) {
                        UiPopupHelper.showError(DaviesArenaActivity.this, "Giá thuê không hợp lệ", "Vui lòng chỉ nhập số nguyên (VNĐ) cho giá thuê sân!");
                    }
                }
            });
            priceRow.addView(btnSavePrice);
            card.addView(priceRow);

            boolean isMaint = "BAO_TRI".equals(c.getTrangThai());
            AppCompatButton btnMaint = isMaint
                    ? createPrimaryPillButton("Kết thúc bảo trì")
                    : createOutlinePillButton("Bật chế độ Bảo trì");
            btnMaint.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if ("BAO_TRI".equals(c.getTrangThai())) {
                        c.setTrangThai("TRONG");
                        sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "TRONG");
                        renderScreen();
                        UiPopupHelper.showSuccessWithIcon(
                                DaviesArenaActivity.this,
                                "✅",
                                "TRẠNG THÁI SÂN",
                                "Đã kết thúc bảo trì!",
                                c.getTenSan() + " đã chuyển về trạng thái TRỐNG và sẵn sàng đón khách đặt lịch."
                        );
                    } else if ("TRONG".equals(c.getTrangThai())) {
                        c.setTrangThai("BAO_TRI");
                        sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "BAO_TRI");
                        renderScreen();
                        UiPopupHelper.showWarningWithIcon(
                                DaviesArenaActivity.this,
                                "🛠️",
                                "CHẾ ĐỘ BẢO TRÌ",
                                "Đã bật chế độ Bảo trì!",
                                c.getTenSan() + " đã tạm ngưng nhận khách để kiểm tra lưới và vệ sinh thảm sân."
                        );
                    } else {
                        UiPopupHelper.showError(
                                DaviesArenaActivity.this,
                                "Không thể bật bảo trì",
                                c.getTenSan() + " hiện đang có khách chơi hoặc đã nhận cọc 30%, chưa thể chuyển sang bảo trì."
                        );
                    }
                }
            });
            card.addView(btnMaint);

            containerDynamicBody.addView(card);
        }

        AppCompatButton btnAddCourt = createPrimaryPillButton("+ Thêm sân mới");
        btnAddCourt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAdminAddCourtModal();
            }
        });
        containerDynamicBody.addView(btnAddCourt);
    }

    /**
     * Tab 3 Admin: Kho dịch vụ (Giống hệt Ảnh 12 + kèm hình ảnh sản phẩm trực quan + Lưu giá SQL Server + Thêm mặt hàng mới)
     */
    private void renderAdminInventoryTab() {
        tvHeaderTitle.setText("Kho dịch vụ");
        tvHeaderSub.setText("Tồn kho trừ tự động khi nhân viên thêm bill");
        tvHeaderGlass.setVisibility(View.GONE);

        for (final DichVuKho item : DataStore.listDichVu) {
            LinearLayout card = createWhiteCard();

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            // Ảnh sản phẩm bo tròn nhỏ gọn + Tên mặt hàng
            CardView thumbWrap = new CardView(this);
            LinearLayout.LayoutParams thumbLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            thumbLp.rightMargin = dp(10);
            thumbWrap.setLayoutParams(thumbLp);
            thumbWrap.setRadius(dp(10));
            thumbWrap.setCardElevation(0f);

            ImageView ivThumb = new ImageView(this);
            ivThumb.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivThumb.setImageResource(getServiceDrawableRes(item.getTenMon()));
            thumbWrap.addView(ivThumb);
            topRow.addView(thumbWrap);

            TextView tvTitle = new TextView(this);
            tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvTitle.setText(item.getBieuTuong() + " " + item.getTenMon());
            tvTitle.setTextColor(Color.parseColor("#1F2937"));
            tvTitle.setTextSize(15.5f);
            tvTitle.setTypeface(null, Typeface.BOLD);
            topRow.addView(tvTitle);

            TextView tvStockPill = createStatusPill("Tồn " + item.getSoLuongTon(),
                    item.getSoLuongTon() < 20 ? "DANG_CHOI" : "DA_COC");
            topRow.addView(tvStockPill);
            card.addView(topRow);

            card.addView(createFieldLabel("Đơn giá (VNĐ)"));

            LinearLayout priceRow = new LinearLayout(this);
            priceRow.setOrientation(LinearLayout.HORIZONTAL);
            priceRow.setGravity(Gravity.CENTER_VERTICAL);

            final EditText edtPrice = createEditableNumberBox(String.valueOf(item.getDonGia()));
            LinearLayout.LayoutParams edtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            edtLp.rightMargin = dp(8);
            edtPrice.setLayoutParams(edtLp);
            edtPrice.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    String val = s.toString().trim();
                    if (!val.isEmpty()) {
                        try {
                            item.setDonGia(Integer.parseInt(val));
                        } catch (NumberFormatException ignored) {}
                    }
                }
            });
            priceRow.addView(edtPrice);

            TextView btnSavePrice = new TextView(this);
            btnSavePrice.setBackgroundResource(R.drawable.bg_pill_teal);
            btnSavePrice.setPadding(dp(14), dp(10), dp(14), dp(10));
            btnSavePrice.setText("Lưu giá");
            btnSavePrice.setTextColor(Color.WHITE);
            btnSavePrice.setTextSize(12.5f);
            btnSavePrice.setTypeface(null, Typeface.BOLD);
            btnSavePrice.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String val = edtPrice.getText().toString().trim();
                    if (val.isEmpty()) {
                        UiPopupHelper.showWarning(DaviesArenaActivity.this, "Chưa nhập đơn giá", "Vui lòng nhập đơn giá hợp lệ cho " + item.getTenMon() + "!");
                        return;
                    }
                    try {
                        int newPrice = Integer.parseInt(val);
                        item.setDonGia(newPrice);
                        sqlHelper.updateServiceAsync(item.getId(), newPrice, item.getSoLuongTon());
                        UiPopupHelper.showSuccessWithIcon(
                                DaviesArenaActivity.this,
                                "🏷️",
                                "CẬP NHẬT KHO DỊCH VỤ",
                                "Lưu đơn giá thành công!",
                                "Đơn giá của " + item.getTenMon() + " đã được cập nhật thành " + formatMoney(newPrice)
                                        + "/" + item.getDonVi() + " (Đồng bộ SQL Server)."
                        );
                    } catch (NumberFormatException e) {
                        UiPopupHelper.showError(DaviesArenaActivity.this, "Đơn giá không hợp lệ", "Vui lòng nhập số nguyên hợp lệ cho đơn giá bán!");
                    }
                }
            });
            priceRow.addView(btnSavePrice);
            card.addView(priceRow);

            AppCompatButton btnRestock = createOutlinePillButton("+ Nhập thêm hàng");
            btnRestock.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAdminRestockModal(item);
                }
            });
            card.addView(btnRestock);

            containerDynamicBody.addView(card);
        }

        AppCompatButton btnAddService = createPrimaryPillButton("+ Thêm mặt hàng mới");
        btnAddService.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAdminAddServiceModal();
            }
        });
        containerDynamicBody.addView(btnAddService);
    }

    // ==================== MODALS VẬN HÀNH SÂN, GỌI NƯỚC CÓ ẢNH & CHẤM SAO ====================

    private void handleStaffCourtClick(final SanCauLong court) {
        String st = court.getTrangThai();
        if ("DA_DAT".equals(st)) {
            LichDatSan found = null;
            for (LichDatSan b : DataStore.listLichDat) {
                if (b.getMaSan() == court.getId() && "DA_COC".equals(b.getTrangThai())) {
                    found = b;
                    break;
                }
            }
            final LichDatSan booking = found;
            LinearLayout root = createModalContainer();
            root.addView(createModalTitle(court.getTenSan() + " – Đã đặt cọc 30%"));

            LinearLayout infoBox = new LinearLayout(this);
            infoBox.setOrientation(LinearLayout.VERTICAL);
            infoBox.setBackgroundResource(R.drawable.bg_input_field_14);
            infoBox.setPadding(dp(14), dp(10), dp(14), dp(10));
            if (booking != null) {
                infoBox.addView(createKeyValueRow("Khách hàng", booking.getTenKhach() + " (" + booking.getSoDienThoai() + ")", false));
                infoBox.addView(createKeyValueRow("Khung giờ", booking.getKhungGio(), false));
                infoBox.addView(createKeyValueRow("Tiền cọc 30% đã trả QR", formatMoney(booking.getTienCoc30()), true));
                int totalDrink = booking.getTienDichVu();
                int paidQr = booking.getTienDichVuDaTraQR();
                int unpaidDrink = Math.max(0, totalDrink - paidQr);
                infoBox.addView(createKeyValueRow("Khách gọi nước trước",
                        totalDrink > 0 ? booking.getChiTietDichVu() : "Chưa gọi món nào", false));
                if (totalDrink > 0) {
                    infoBox.addView(createKeyValueRow("Thanh toán tiền nước",
                            unpaidDrink == 0 ? ("Đã trả VietQR (" + formatMoney(paidQr) + ")")
                                    : ("Cộng bill (" + formatMoney(unpaidDrink) + " chưa thu)"), false));
                }
            } else {
                infoBox.addView(createKeyValueRow("Trạng thái", "Khách đã đặt cọc 30% qua VietQR", false));
            }
            root.addView(infoBox);

            if (booking != null) {
                ArrayList<DataStore.DonGoiDichVu> preOrders = getServiceOrdersForBooking(booking.getId(), court.getId());
                for (DataStore.DonGoiDichVu ord : preOrders) {
                    root.addView(buildCompactServiceOrderRow(ord, booking, true));
                }
            }

            final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
            AppCompatButton btnCheckIn = createPrimaryPillButton("🏸 Check-in Mở sân cho khách vào chơi");
            btnCheckIn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    court.setTrangThai("DANG_CHOI");
                    sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "DANG_CHOI");
                    if (booking != null) {
                        booking.setTrangThai("DANG_CHOI");
                        booking.setStartTimeMillis(System.currentTimeMillis());
                    }
                    dlg.dismiss();
                    renderScreen();
                    UiPopupHelper.showSuccessWithIcon(
                            DaviesArenaActivity.this,
                            "🏸",
                            "CHECK-IN MỞ SÂN",
                            "Đã mở " + court.getTenSan() + " thành công!",
                            court.getTenSan() + " đã chuyển sang trạng thái ĐANG CHƠI (Màu đỏ).\nĐồng hồ tính giờ thực tế đã bắt đầu đếm từ 00:00:00."
                    );
                }
            });
            root.addView(btnCheckIn);

            if (booking != null) {
                AppCompatButton btnPreDrink = createOutlinePillButton("+ Thêm nước uống / phụ kiện cho sân này");
                btnPreDrink.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        showStaffAddServiceVisualModal(court, booking);
                    }
                });
                root.addView(btnPreDrink);
            }

            AppCompatButton btnClose = createOutlinePillButton("Đóng");
            btnClose.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });
            root.addView(btnClose);
            dlg.show();

        } else if ("DANG_CHOI".equals(st)) {
            LichDatSan active = null;
            for (LichDatSan b : DataStore.listLichDat) {
                if (b.getMaSan() == court.getId() && "DANG_CHOI".equals(b.getTrangThai())) {
                    active = b;
                    break;
                }
            }
            if (active == null && !DataStore.listLichDat.isEmpty()) {
                active = DataStore.listLichDat.get(0);
            }
            if (active != null) {
                showStaffPlayingModal(court, active);
            }
        } else if ("TRONG".equals(st)) {
            LichDatSan pendingBook = null;
            LichDatSan completedBook = null;
            for (LichDatSan b : DataStore.listLichDat) {
                if (b.getMaSan() == court.getId()) {
                    if ("CHO_DUYET".equals(b.getTrangThai()) && pendingBook == null) {
                        pendingBook = b;
                    } else if ("HOAN_THANH".equals(b.getTrangThai()) && completedBook == null) {
                        completedBook = b;
                    }
                }
            }
            final LichDatSan fPending = pendingBook;
            final LichDatSan fCompleted = completedBook;

            LinearLayout root = createModalContainer();
            root.addView(createModalTitle(court.getTenSan() + " – Thông tin & Mở sân"));

            final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

            // Nếu sân này đang có đơn đặt cọc chờ duyệt -> hiện ngay trên đầu để nhân viên duyệt luôn
            if (fPending != null) {
                LinearLayout pendBox = new LinearLayout(this);
                pendBox.setOrientation(LinearLayout.VERTICAL);
                pendBox.setBackgroundResource(R.drawable.bg_badge_gold);
                pendBox.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.bottomMargin = dp(8);
                pendBox.setLayoutParams(pLp);

                TextView tvPT = new TextView(this);
                tvPT.setText("🔔 Khách vừa đặt cọc chờ duyệt trên " + court.getTenSan());
                tvPT.setTextColor(Color.parseColor("#92400E"));
                tvPT.setTextSize(13.5f);
                tvPT.setTypeface(null, Typeface.BOLD);
                pendBox.addView(tvPT);

                pendBox.addView(createKeyValueRow("Khách hàng", fPending.getTenKhach() + " (" + fPending.getSoDienThoai() + ")", false));
                pendBox.addView(createKeyValueRow("Khung giờ", fPending.getKhungGio(), false));
                pendBox.addView(createKeyValueRow("Cọc 30% VietQR", formatMoney(fPending.getTienCoc30()), true));

                AppCompatButton btnApproveHere = createPrimaryPillButton("✓ Xác nhận duyệt cọc 30% cho " + fPending.getTenKhach());
                btnApproveHere.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        fPending.setTrangThai("DA_COC");
                        court.setTrangThai("DA_DAT");
                        sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "DA_DAT");
                        DataStore.caHienTaiCocQR += fPending.getTienCoc30();
                        DataStore.listHoaDonCaHienTai.add(0, new DataStore.HoaDonChiTiet(
                                "HD-CA-0" + (DataStore.listHoaDonCaHienTai.size() + 1),
                                DataStore.getRealTodayDateStr(), fPending.getTenSan(), fPending.getKhungGio(),
                                fPending.getTenKhach(), fPending.getSoDienThoai(), currentUserName, "Ca Hiện Tại",
                                fPending.getTienCoc30(), 0, 0, "Đã cọc 30% qua VietQR", "DA_COC"
                        ));
                        dlg.dismiss();
                        renderScreen();
                        UiPopupHelper.showSuccessWithIcon(
                                DaviesArenaActivity.this,
                                "✅",
                                "DUYỆT CỌC VIETQR",
                                "Đã duyệt cọc " + court.getTenSan() + " thành công!",
                                "Khoản cọc " + formatMoney(fPending.getTienCoc30()) + " đã ghi vào Doanh thu ca hiện tại."
                        );
                    }
                });
                pendBox.addView(btnApproveHere);
                root.addView(pendBox);
            }

            // Nếu sân này vừa có lượt chơi đã hoàn thành & thanh toán trong ngày -> hiển thị thông tin lượt vừa thanh toán
            if (fCompleted != null) {
                LinearLayout doneBox = new LinearLayout(this);
                doneBox.setOrientation(LinearLayout.VERTICAL);
                doneBox.setBackgroundResource(R.drawable.bg_note_mint);
                doneBox.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dLp.bottomMargin = dp(8);
                doneBox.setLayoutParams(dLp);

                TextView tvDT = new TextView(this);
                tvDT.setText("✅ Lượt gần nhất trong ngày: Đã thanh toán 100%");
                tvDT.setTextColor(Color.parseColor("#065F46"));
                tvDT.setTextSize(13f);
                tvDT.setTypeface(null, Typeface.BOLD);
                doneBox.addView(tvDT);

                doneBox.addView(createKeyValueRow("Khách hàng", fCompleted.getTenKhach() + " (" + fCompleted.getKhungGio() + ")", false));
                String drinkDone = (fCompleted.getChiTietDichVu() != null && !fCompleted.getChiTietDichVu().isEmpty())
                        ? (fCompleted.getChiTietDichVu() + " (" + formatMoney(fCompleted.getTienDichVu()) + ")")
                        : "Không gọi nước";
                doneBox.addView(createKeyValueRow("Nước đã gọi", drinkDone, false));
                doneBox.addView(createKeyValueRow("Tổng đã thanh toán",
                        formatMoney(fCompleted.getTienSan() + fCompleted.getTienDichVu()), false));
                root.addView(doneBox);
            }

            root.addView(createFieldLabel("Tên khách vãng lai nhận sân ngay"));
            final EditText edtGuestName = new EditText(this);
            edtGuestName.setBackgroundResource(R.drawable.bg_input_field_14);
            edtGuestName.setPadding(dp(12), dp(10), dp(12), dp(10));
            edtGuestName.setText("Khách vãng lai tại quầy");
            edtGuestName.setTextColor(Color.parseColor("#1F2937"));
            edtGuestName.setTextSize(14f);
            root.addView(edtGuestName);

            root.addView(createFieldLabel("Số điện thoại liên hệ"));
            final EditText edtGuestPhone = createEditableNumberBox("0909888777");
            root.addView(edtGuestPhone);

            root.addView(createFieldLabel("Số giờ đăng ký chơi"));
            final int[] chosenHours = {2};
            final TextView tvEstMoney = new TextView(this);
            tvEstMoney.setPadding(0, dp(6), 0, dp(4));
            tvEstMoney.setTextColor(Color.parseColor("#065F46"));
            tvEstMoney.setTextSize(14f);
            tvEstMoney.setTypeface(null, Typeface.BOLD);
            tvEstMoney.setText("Tiền sân tạm tính (2 giờ): " + formatMoney(court.getGiaMoiGio() * 2));

            ArrayList<String> hourOpts = new ArrayList<>();
            hourOpts.add("1 giờ (" + formatMoney(court.getGiaMoiGio()) + ")");
            hourOpts.add("2 giờ (" + formatMoney(court.getGiaMoiGio() * 2) + ")");
            hourOpts.add("3 giờ (" + formatMoney(court.getGiaMoiGio() * 3) + ")");
            Spinner spHours = createStyledSpinner(hourOpts, 1, new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    chosenHours[0] = position + 1;
                    tvEstMoney.setText("Tiền sân tạm tính (" + chosenHours[0] + " giờ): "
                            + formatMoney(court.getGiaMoiGio() * chosenHours[0]));
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {}
            });
            root.addView(spHours);
            root.addView(tvEstMoney);

            AppCompatButton btnWalkIn = createPrimaryPillButton("🏸 Check-in Mở sân khách vãng lai");
            btnWalkIn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String gName = edtGuestName.getText().toString().trim();
                    if (gName.isEmpty()) gName = "Khách vãng lai tại quầy";
                    String gPhone = edtGuestPhone.getText().toString().trim();
                    if (gPhone.isEmpty()) gPhone = "0909888777";
                    int hrs = chosenHours[0];

                    court.setTrangThai("DANG_CHOI");
                    sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "DANG_CHOI");
                    LichDatSan walkIn = new LichDatSan(
                            DataStore.nextId(), court.getId(), court.getTenSan(),
                            gName, gPhone,
                            "Tại quầy", "Hôm nay • Khách tại quầy (" + hrs + " giờ)",
                            court.getGiaMoiGio() * hrs, 0, 0, "DANG_CHOI", getShiftStaffForHour(14), false
                    );
                    walkIn.setStartTimeMillis(System.currentTimeMillis());
                    DataStore.listLichDat.add(0, walkIn);
                    dlg.dismiss();
                    renderScreen();
                    UiPopupHelper.showSuccessWithIcon(
                            DaviesArenaActivity.this,
                            "🏸",
                            "MỞ SÂN KHÁCH VÃNG LAI",
                            "Đã mở " + court.getTenSan() + " cho " + gName + "!",
                            court.getTenSan() + " (" + hrs + " giờ • " + formatMoney(court.getGiaMoiGio() * hrs)
                                    + ") đã chuyển sang ĐANG CHƠI và bắt đầu tính giờ."
                    );
                }
            });
            root.addView(btnWalkIn);

            AppCompatButton btnClose = createOutlinePillButton("Đóng");
            btnClose.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });
            root.addView(btnClose);
            dlg.show();
        } else {
            UiPopupHelper.showInfo(
                    this,
                    "🛠️",
                    "TRẠNG THÁI SÂN",
                    court.getTenSan() + " đang bảo trì",
                    court.getTenSan() + " hiện đang tạm ngưng hoạt động để bảo trì định kỳ."
            );
        }
    }

    private void showStaffPlayingModal(final SanCauLong court, final LichDatSan booking) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle(court.getTenSan() + " – Đang chơi"));

        LinearLayout redBox = new LinearLayout(this);
        redBox.setOrientation(LinearLayout.VERTICAL);
        redBox.setGravity(Gravity.CENTER);
        redBox.setBackgroundResource(R.drawable.bg_badge_bad);
        redBox.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView tvTimer = new TextView(this);
        tvTimer.setTextColor(Color.parseColor("#DC2626"));
        tvTimer.setTextSize(30f);
        tvTimer.setTypeface(null, Typeface.BOLD);
        registerTimerView(tvTimer, court.getId());
        redBox.addView(tvTimer);

        TextView tvSub = new TextView(this);
        tvSub.setText(booking.getKhungGio() + "\nKhách: " + booking.getTenKhach());
        tvSub.setGravity(Gravity.CENTER);
        tvSub.setTextColor(Color.parseColor("#991B1B"));
        tvSub.setTextSize(12.5f);
        redBox.addView(tvSub);
        root.addView(redBox);

        root.addView(createSectionHeading("Tình trạng gọi nước & Thanh toán"));
        ArrayList<DataStore.DonGoiDichVu> courtOrders = getServiceOrdersForBooking(booking.getId(), booking.getMaSan());
        int totalDrink = booking.getTienDichVu();
        int paidQr = booking.getTienDichVuDaTraQR();
        int unpaidBill = Math.max(0, totalDrink - paidQr);

        LinearLayout drinkSumBox = new LinearLayout(this);
        drinkSumBox.setOrientation(LinearLayout.VERTICAL);
        drinkSumBox.setBackgroundResource(R.drawable.bg_input_field_14);
        drinkSumBox.setPadding(dp(12), dp(8), dp(12), dp(8));

        if (totalDrink == 0 && courtOrders.isEmpty()) {
            drinkSumBox.addView(createKeyValueRow("Tình trạng gọi món", "Khách chưa gọi nước / phụ kiện", false));
        } else {
            String itemsStr = (booking.getChiTietDichVu() != null && !booking.getChiTietDichVu().trim().isEmpty())
                    ? booking.getChiTietDichVu() : "Nước uống & phụ kiện";
            drinkSumBox.addView(createKeyValueRow("Món đã gọi", itemsStr, false));
            drinkSumBox.addView(createKeyValueRow("Tổng tiền nước", formatMoney(totalDrink), false));
            drinkSumBox.addView(createKeyValueRow("Đã thanh toán VietQR", formatMoney(paidQr), false));
            drinkSumBox.addView(createKeyValueRow("Còn phải thu cuối giờ", formatMoney(unpaidBill), unpaidBill > 0));
        }
        root.addView(drinkSumBox);

        if (!courtOrders.isEmpty()) {
            for (DataStore.DonGoiDichVu ord : courtOrders) {
                root.addView(buildCompactServiceOrderRow(ord, booking, true));
            }
        }

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnAddSvc = createOutlinePillButton("+ Thêm dịch vụ/nước uống");
        btnAddSvc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffAddServiceVisualModal(court, booking);
            }
        });
        root.addView(btnAddSvc);

        AppCompatButton btnCheckout = createRedPillButton("Trả sân & Thanh toán (Check-out)");
        btnCheckout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffCheckoutBillModal(court, booking);
            }
        });
        root.addView(btnCheckout);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);

        dlg.show();
    }

    /**
     * Modal Thêm dịch vụ/nước uống có ảnh chai nước suối, Revive, cầu lông, vợt + nút [-] [+] trực quan
     * Dùng chung cho cả Khách hàng (gọi nước từ App khi đang chơi) và Nhân viên trực quầy!
     */
    private void showStaffAddServiceVisualModal(final SanCauLong court, final LichDatSan booking) {
        final boolean isCustomerOrdering = "CUSTOMER".equals(currentRole);
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle((isCustomerOrdering ? "🥤 Gọi nước tận sân • " : "Thêm dịch vụ • ") + court.getTenSan()));
        if (booking.getChiTietDichVu() != null && !booking.getChiTietDichVu().trim().isEmpty()) {
            root.addView(createMintNote("Đã gọi trên sân này: " + booking.getChiTietDichVu()
                    + " (" + formatMoney(booking.getTienDichVu()) + ")"));
        }

        final boolean[] staffPaidNow = {false};
        if (!isCustomerOrdering) {
            root.addView(createFieldLabel("Trạng thái thanh toán món vừa thêm"));
            final LinearLayout payModeRow = new LinearLayout(this);
            payModeRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams pmLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pmLp.bottomMargin = dp(6);
            payModeRow.setLayoutParams(pmLp);

            final TextView[] modeChips = new TextView[2];
            modeChips[0] = createQuickFilterChip("🧾 Cộng bill cuối giờ", true, true, null);
            modeChips[1] = createQuickFilterChip("📲 Đã thu tiền / QR ngay", false, false, null);

            modeChips[0].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    staffPaidNow[0] = false;
                    modeChips[0].setBackgroundResource(R.drawable.bg_pill_teal);
                    modeChips[0].setTextColor(Color.WHITE);
                    modeChips[1].setBackgroundResource(R.drawable.bg_input_field_14);
                    modeChips[1].setTextColor(Color.parseColor("#065F46"));
                }
            });
            modeChips[1].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    staffPaidNow[0] = true;
                    modeChips[1].setBackgroundResource(R.drawable.bg_pill_teal);
                    modeChips[1].setTextColor(Color.WHITE);
                    modeChips[0].setBackgroundResource(R.drawable.bg_input_field_14);
                    modeChips[0].setTextColor(Color.parseColor("#065F46"));
                }
            });
            payModeRow.addView(modeChips[0]);
            payModeRow.addView(modeChips[1]);
            root.addView(payModeRow);
        }

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        for (final DichVuKho item : DataStore.listDichVu) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));

            CardView cvImg = new CardView(this);
            LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(dp(48), dp(48));
            imgLp.rightMargin = dp(10);
            cvImg.setLayoutParams(imgLp);
            cvImg.setRadius(dp(12));
            cvImg.setCardElevation(0f);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageResource(getServiceDrawableRes(item.getTenMon()));
            cvImg.addView(iv);
            row.addView(cvImg);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvName = new TextView(this);
            tvName.setText(item.getTenMon());
            tvName.setTextColor(Color.parseColor("#1F2937"));
            tvName.setTextSize(14f);
            tvName.setTypeface(null, Typeface.BOLD);
            info.addView(tvName);

            final TextView tvSub = new TextView(this);
            tvSub.setText(formatMoney(item.getDonGia()) + " • tồn " + item.getSoLuongTon());
            tvSub.setTextColor(Color.parseColor("#6B7280"));
            tvSub.setTextSize(12f);
            info.addView(tvSub);
            row.addView(info);

            final int[] qty = {1};
            TextView btnMinus = new TextView(this);
            btnMinus.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
            btnMinus.setBackgroundResource(R.drawable.bg_card_soft_22);
            btnMinus.setGravity(Gravity.CENTER);
            btnMinus.setText("−");
            btnMinus.setTextSize(16f);
            btnMinus.setTypeface(null, Typeface.BOLD);

            final TextView tvQty = new TextView(this);
            tvQty.setLayoutParams(new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
            tvQty.setGravity(Gravity.CENTER);
            tvQty.setText("1");
            tvQty.setTextColor(Color.parseColor("#1F2937"));
            tvQty.setTypeface(null, Typeface.BOLD);

            TextView btnPlus = new TextView(this);
            btnPlus.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
            btnPlus.setBackgroundResource(R.drawable.bg_card_soft_22);
            btnPlus.setGravity(Gravity.CENTER);
            btnPlus.setText("+");
            btnPlus.setTextColor(Color.parseColor("#059669"));
            btnPlus.setTextSize(16f);
            btnPlus.setTypeface(null, Typeface.BOLD);

            btnMinus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (qty[0] > 1) {
                        qty[0]--;
                        tvQty.setText(String.valueOf(qty[0]));
                    }
                }
            });

            btnPlus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (qty[0] < item.getSoLuongTon()) {
                        qty[0]++;
                        tvQty.setText(String.valueOf(qty[0]));
                    }
                }
            });

            TextView btnAdd = new TextView(this);
            LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            addLp.leftMargin = dp(6);
            btnAdd.setLayoutParams(addLp);
            btnAdd.setBackgroundResource(R.drawable.bg_pill_teal);
            btnAdd.setPadding(dp(12), 0, dp(12), 0);
            btnAdd.setGravity(Gravity.CENTER);
            btnAdd.setText(isCustomerOrdering ? "Gọi món" : "Thêm");
            btnAdd.setTextColor(Color.WHITE);
            btnAdd.setTextSize(12f);
            btnAdd.setTypeface(null, Typeface.BOLD);
            btnAdd.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (item.getSoLuongTon() < qty[0]) {
                        UiPopupHelper.showError(
                                DaviesArenaActivity.this,
                                "Không đủ tồn kho",
                                "Số lượng tồn kho của " + item.getTenMon() + " hiện không đủ để xuất thêm!"
                        );
                        return;
                    }
                    int subTotal = qty[0] * item.getDonGia();
                    item.setSoLuongTon(item.getSoLuongTon() - qty[0]);
                    sqlHelper.updateServiceAsync(item.getId(), item.getDonGia(), item.getSoLuongTon());
                    booking.setTienDichVu(booking.getTienDichVu() + subTotal);
                    boolean paidImmediately = !isCustomerOrdering && staffPaidNow[0];
                    if (paidImmediately) {
                        booking.setTienDichVuDaTraQR(booking.getTienDichVuDaTraQR() + subTotal);
                        DataStore.caHienTaiDichVu += subTotal;
                    }

                    DataStore.DonGoiDichVu staffOrd = new DataStore.DonGoiDichVu(
                            DataStore.nextServiceOrderCode(),
                            booking.getId(),
                            booking.getMaSan(),
                            booking.getTenSan(),
                            "Tại quầy",
                            qty[0] + "× " + item.getTenMon(),
                            "",
                            subTotal,
                            isCustomerOrdering ? "CHO_GIAO" : "DA_GIAO",
                            paidImmediately
                    );
                    staffOrd.itemQuantities.put(item.getId(), qty[0]);
                    DataStore.listDonDichVu.add(0, staffOrd);
                    rebuildBookingServiceSummary(booking);

                    tvSub.setText(formatMoney(item.getDonGia()) + " • tồn " + item.getSoLuongTon());
                    renderScreen();
                    UiPopupHelper.showSuccessWithIcon(
                            DaviesArenaActivity.this,
                            "🥤",
                            isCustomerOrdering ? "ĐẶT NƯỚC & PHỤ KIỆN TẬN SÂN" : "THÊM DỊCH VỤ VÀO SÂN",
                            "Đã thêm " + qty[0] + " × " + item.getTenMon() + "!",
                            (isCustomerOrdering
                                    ? ("Yêu cầu giao " + qty[0] + " × " + item.getTenMon() + " ra " + court.getTenSan() + " đã được gửi tới quầy trực!\n")
                                    : "")
                                    + "Cộng thêm " + formatMoney(qty[0] * item.getDonGia()) + " vào hóa đơn " + court.getTenSan()
                                    + " (Tổng nước: " + formatMoney(booking.getTienDichVu()) + ")."
                    );
                }
            });

            row.addView(btnMinus);
            row.addView(tvQty);
            row.addView(btnPlus);
            row.addView(btnAdd);
            root.addView(row);
        }

        AppCompatButton btnBack = createOutlinePillButton(isCustomerOrdering ? "Hoàn tất & Đóng" : "Quay lại");
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (isCustomerOrdering) {
                    renderScreen();
                } else {
                    showStaffPlayingModal(court, booking);
                }
            }
        });
        root.addView(btnBack);
        dlg.show();
    }

    private void showStaffCheckoutBillModal(final SanCauLong court, final LichDatSan booking) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Hóa đơn chốt tiền – " + court.getTenSan()));

        final int due = Math.max(0, booking.getTienSan() + booking.getTienDichVu()
                - booking.getTienCoc30() - booking.getTienDichVuDaTraQR());

        LinearLayout mintCard = new LinearLayout(this);
        mintCard.setOrientation(LinearLayout.VERTICAL);
        mintCard.setBackgroundResource(R.drawable.bg_note_mint);
        mintCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        mintCard.addView(createKeyValueRow("[+] Tiền sân thực tế", formatMoney(booking.getTienSan()), false));
        mintCard.addView(createKeyValueRow("[+] Tiền dịch vụ đã dùng", formatMoney(booking.getTienDichVu()), false));
        if (booking.getChiTietDichVu() != null && !booking.getChiTietDichVu().trim().isEmpty()) {
            mintCard.addView(createKeyValueRow("    Chi tiết món", booking.getChiTietDichVu(), false));
        }
        mintCard.addView(createKeyValueRow("[-] Khấu trừ tiền cọc 30%", "-" + formatMoney(booking.getTienCoc30()), false));
        if (booking.getTienDichVuDaTraQR() > 0) {
            mintCard.addView(createKeyValueRow("[-] Nước đã trả qua VietQR", "-" + formatMoney(booking.getTienDichVuDaTraQR()), false));
        }
        mintCard.addView(createKeyValueRow("[=] TỔNG CẦN THU THÊM", formatMoney(due), true));
        root.addView(mintCard);

        root.addView(createFieldLabel("Nhân viên thu ngân"));
        final ArrayList<String> staffNames = new ArrayList<>();
        for (NhanVienUyTin nv : DataStore.listNhanVien) {
            staffNames.add(nv.getHoTen());
        }
        final int[] chosenCashier = {selectedStaffIndex};
        Spinner spCashier = createStyledSpinner(staffNames, selectedStaffIndex, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                chosenCashier[0] = position;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        root.addView(spCashier);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnFinish = createPrimaryPillButton("Hoàn tất thu tiền");
        btnFinish.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int thuQuay = Math.max(0, booking.getTienSan() - booking.getTienCoc30());
                int unpaidDrinkAtCounter = Math.max(0, booking.getTienDichVu() - booking.getTienDichVuDaTraQR());
                DataStore.caHienTaiTaiQuay += thuQuay;
                DataStore.caHienTaiDichVu += unpaidDrinkAtCounter;
                DataStore.caHienTaiSoDon++;
                booking.setTrangThai("HOAN_THANH");
                String cashierName = staffNames.get(chosenCashier[0]);
                booking.setNhanVienThu(cashierName);
                court.setTrangThai("TRONG");
                sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "TRONG");

                // Đánh dấu mọi đơn nước đang CHO_GIAO của sân này thành DA_GIAO
                for (DataStore.DonGoiDichVu d : DataStore.listDonDichVu) {
                    if ((d.bookingId == booking.getId() || d.maSan == court.getId()) && "CHO_GIAO".equals(d.trangThai)) {
                        d.trangThai = "DA_GIAO";
                    }
                }

                String svcDetail = (booking.getChiTietDichVu() != null && !booking.getChiTietDichVu().trim().isEmpty())
                        ? booking.getChiTietDichVu()
                        : (booking.getTienDichVu() > 0 ? "Nước uống & phụ kiện tại sân" : "Không gọi dịch vụ");

                // Lưu vào danh sách hóa đơn của Ca Hiện Tại (Khi nhân viên bấm Kết ca & Bàn giao mới đẩy sang báo cáo Quản lý)
                boolean updatedInShift = false;
                for (DataStore.HoaDonChiTiet hd : DataStore.listHoaDonCaHienTai) {
                    if ("DA_COC".equals(hd.trangThai) && hd.tenSan.equals(court.getTenSan())) {
                        hd.trangThai = "HOAN_THANH";
                        hd.nhanVienThu = cashierName;
                        hd.caTruc = DataStore.listNhanVien.get(chosenCashier[0]).getChucVu();
                        hd.tienThuTaiQuay = thuQuay;
                        hd.tienDichVu = booking.getTienDichVu();
                        hd.chiTietDichVu = svcDetail;
                        updatedInShift = true;
                        break;
                    }
                }
                if (!updatedInShift) {
                    DataStore.listHoaDonCaHienTai.add(0, new DataStore.HoaDonChiTiet(
                            "HD-CA-0" + (DataStore.listHoaDonCaHienTai.size() + 1),
                            DataStore.getRealTodayDateStr(), court.getTenSan(), booking.getKhungGio(),
                            booking.getTenKhach(), booking.getSoDienThoai(), cashierName,
                            DataStore.listNhanVien.get(chosenCashier[0]).getChucVu(),
                            booking.getTienCoc30(), thuQuay, booking.getTienDichVu(),
                            svcDetail,
                            "HOAN_THANH"
                    ));
                }

                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "💰",
                        "HOÀN TẤT THU TIỀN TRONG CA",
                        "Đã thu thêm " + formatMoney(due) + " vào Ca trực!",
                        "• Doanh thu ca hiện tại của bạn: " + formatMoney(DataStore.getTongDoanhThuCaHienTai())
                                + "\n• Hãy vào tab [📅 Ca trực] và bấm [Kết ca & Bàn giao doanh thu] khi hết ca để đẩy số liệu sang trang Quản lý."
                );
            }
        });
        root.addView(btnFinish);

        AppCompatButton btnBack = createOutlinePillButton("Quay lại");
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffPlayingModal(court, booking);
            }
        });
        root.addView(btnBack);
        dlg.show();
    }

    private void showCustomerRateStaffModal(final LichDatSan booking) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Đánh giá nhân viên phục vụ"));

        TextView tvStaffInfo = new TextView(this);
        tvStaffInfo.setGravity(Gravity.CENTER);
        tvStaffInfo.setText("🧑‍💼 " + booking.getNhanVienThu() + "\nThu ngân ca của bạn");
        tvStaffInfo.setTextColor(Color.parseColor("#1F2937"));
        tvStaffInfo.setTextSize(14.5f);
        tvStaffInfo.setTypeface(null, Typeface.BOLD);
        root.addView(tvStaffInfo);

        final int[] selectedStars = {5};
        final LinearLayout starsRow = new LinearLayout(this);
        starsRow.setOrientation(LinearLayout.HORIZONTAL);
        starsRow.setGravity(Gravity.CENTER);
        starsRow.setPadding(0, dp(10), 0, dp(2));

        final TextView tvStarMood = new TextView(this);
        tvStarMood.setGravity(Gravity.CENTER);
        tvStarMood.setText("Tuyệt vời • Rất hài lòng (5/5)");
        tvStarMood.setTextColor(Color.parseColor("#065F46"));
        tvStarMood.setTextSize(12.5f);
        tvStarMood.setTypeface(null, Typeface.BOLD);
        tvStarMood.setPadding(0, 0, 0, dp(6));

        final String[] positiveTags = {"Phục vụ nhiệt tình", "Giao nước nhanh", "Sân sạch đẹp", "Check-in nhanh"};
        final String[] neutralTags = {"Phục vụ tạm ổn", "Giao nước hơi chậm", "Sân hơi nóng", "Chờ nhận sân lâu"};
        final String[] negativeTags = {"Thái độ chưa tốt", "Giao nước quá chậm", "Làm thủ tục lâu", "Sân chưa vệ sinh"};

        final String[] currentTagOptions = {
                positiveTags[0], positiveTags[1], positiveTags[2], positiveTags[3]
        };
        final boolean[] tagSelected = {true, true, false, false};
        final TextView[] tagViews = new TextView[4];

        final TextView tvTagSectionLabel = createFieldLabel("Chọn nhanh lời khen");
        final EditText edtComment = new EditText(this);
        edtComment.setBackgroundResource(R.drawable.bg_input_field_14);
        edtComment.setPadding(dp(12), dp(10), dp(12), dp(10));
        edtComment.setHint("Chia sẻ trải nghiệm của bạn...");
        edtComment.setText("Phục vụ nhiệt tình, giao nước ra sân nhanh!");
        edtComment.setTextSize(13.5f);

        final Runnable refreshTagChipStyles = new Runnable() {
            @Override
            public void run() {
                boolean isLowRating = selectedStars[0] <= 2;
                for (int i = 0; i < 4; i++) {
                    if (tagViews[i] == null) continue;
                    tagViews[i].setText(currentTagOptions[i]);
                    if (tagSelected[i]) {
                        tagViews[i].setBackgroundResource(isLowRating ? R.drawable.bg_badge_bad : R.drawable.bg_pill_teal);
                        tagViews[i].setTextColor(isLowRating ? Color.parseColor("#991B1B") : Color.WHITE);
                    } else {
                        tagViews[i].setBackgroundResource(R.drawable.bg_input_field_14);
                        tagViews[i].setTextColor(isLowRating ? Color.parseColor("#991B1B") : Color.parseColor("#065F46"));
                    }
                }
            }
        };

        final TextView[] starViews = new TextView[5];
        for (int i = 0; i < 5; i++) {
            final int starVal = i + 1;
            TextView tvStar = new TextView(this);
            tvStar.setText("⭐");
            tvStar.setTextSize(30f);
            tvStar.setPadding(dp(4), 0, dp(4), 0);
            tvStar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedStars[0] = starVal;
                    for (int k = 0; k < 5; k++) {
                        starViews[k].setAlpha(k < starVal ? 1.0f : 0.28f);
                    }
                    String[] srcTags;
                    if (starVal <= 2) {
                        srcTags = negativeTags;
                        tvStarMood.setText(starVal == 1
                                ? "Rất tệ • Cần phản ánh gấp (1/5)"
                                : "Không hài lòng • Cần chấn chỉnh (2/5)");
                        tvStarMood.setTextColor(Color.parseColor("#DC2626"));
                        tvTagSectionLabel.setText("Chọn vấn đề bạn chưa hài lòng");
                        edtComment.setText("Nhân viên làm thủ tục chậm, phục vụ chưa chu đáo.");
                    } else if (starVal == 3) {
                        srcTags = neutralTags;
                        tvStarMood.setText("Bình thường • Cần cải thiện thêm (3/5)");
                        tvStarMood.setTextColor(Color.parseColor("#D97706"));
                        tvTagSectionLabel.setText("Chọn góp ý cải thiện");
                        edtComment.setText("Dịch vụ tạm ổn, cần hỗ trợ nhanh hơn.");
                    } else {
                        srcTags = positiveTags;
                        tvStarMood.setText(starVal == 5
                                ? "Tuyệt vời • Rất hài lòng (5/5)"
                                : "Tốt • Hài lòng phục vụ (4/5)");
                        tvStarMood.setTextColor(Color.parseColor("#065F46"));
                        tvTagSectionLabel.setText("Chọn nhanh lời khen");
                        edtComment.setText("Phục vụ nhiệt tình, giao nước ra sân nhanh!");
                    }
                    for (int idx = 0; idx < 4; idx++) {
                        currentTagOptions[idx] = srcTags[idx];
                        tagSelected[idx] = (idx < 2);
                    }
                    refreshTagChipStyles.run();
                }
            });
            starViews[i] = tvStar;
            starsRow.addView(tvStar);
        }
        root.addView(starsRow);
        root.addView(tvStarMood);
        root.addView(tvTagSectionLabel);

        LinearLayout tagRow1 = new LinearLayout(this);
        tagRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.bottomMargin = dp(6);
        tagRow1.setLayoutParams(tLp);

        LinearLayout tagRow2 = new LinearLayout(this);
        tagRow2.setOrientation(LinearLayout.HORIZONTAL);
        tagRow2.setLayoutParams(tLp);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            final TextView chip = createQuickFilterChip(currentTagOptions[i], tagSelected[i], i % 2 == 0, null);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tagSelected[idx] = !tagSelected[idx];
                    refreshTagChipStyles.run();
                }
            });
            tagViews[i] = chip;
            if (i < 2) tagRow1.addView(chip);
            else tagRow2.addView(chip);
        }
        root.addView(tagRow1);
        root.addView(tagRow2);

        root.addView(createFieldLabel("Nhận xét chi tiết"));
        root.addView(edtComment);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnSend = createPrimaryPillButton("Gửi đánh giá");
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int st = selectedStars[0];
                String cmt = edtComment.getText().toString().trim();
                booking.setDaDanhGia(true);
                int staffIdx = 0;
                for (int i = 0; i < DataStore.listNhanVien.size(); i++) {
                    NhanVienUyTin nv = DataStore.listNhanVien.get(i);
                    if (nv.getHoTen().equals(booking.getNhanVienThu())) {
                        nv.themDanhGia(st, cmt);
                        staffIdx = i;
                        break;
                    }
                }
                ArrayList<String> chosenChips = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    if (tagSelected[i]) chosenChips.add(currentTagOptions[i]);
                }
                String cleanReviewer = (currentUserName == null || currentUserName.contains("\uFFFD")
                        || "Khách Hàng".equalsIgnoreCase(currentUserName.trim()))
                        ? "Nguyễn Minh Khang" : currentUserName.trim();
                DataStore.listReview.add(0, new DataStore.ReviewItem(
                        staffIdx, booking.getNhanVienThu(), cleanReviewer, st,
                        cmt.isEmpty() ? "(Không có nhận xét)" : cmt,
                        chosenChips.toArray(new String[0])));
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "⭐",
                        "ĐÁNH GIÁ NHÂN VIÊN",
                        "Gửi đánh giá thành công!",
                        "Cảm ơn bạn đã chấm " + st + " sao cho nhân viên " + booking.getNhanVienThu() + ".\n"
                                + "Nhận xét của bạn đã được đồng bộ vào Bảng xếp hạng uy tín."
                );
            }
        });
        root.addView(btnSend);
        dlg.show();
    }

    private void showAdminRestockModal(final DichVuKho item) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Nhập thêm: " + item.getTenMon()));
        root.addView(createFieldLabel("Số lượng nhập"));

        final EditText edtQty = createEditableNumberBox("10");
        root.addView(edtQty);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnOk = createPrimaryPillButton("Xác nhận nhập kho");
        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String s = edtQty.getText().toString().trim();
                if (!s.isEmpty()) {
                    try {
                        int add = Integer.parseInt(s);
                        if (add > 0) {
                            item.setSoLuongTon(item.getSoLuongTon() + add);
                            sqlHelper.updateServiceAsync(item.getId(), item.getDonGia(), item.getSoLuongTon());
                            dlg.dismiss();
                            renderScreen();
                            UiPopupHelper.showSuccessWithIcon(
                                    DaviesArenaActivity.this,
                                    "📦",
                                    "NHẬP KHO DỊCH VỤ",
                                    "Nhập thêm hàng thành công!",
                                    "Đã nhập thêm +" + add + " " + item.getDonVi() + " " + item.getTenMon() + ".\n"
                                            + "Tồn kho mới: " + item.getSoLuongTon() + " " + item.getDonVi() + " (Đã đồng bộ SQL Server)."
                            );
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        });
        root.addView(btnOk);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAdminRevenueDetailModal() {
        DataStore.DailyRevenueRecord d = DataStore.getRevenueRecordForDate(
                adminSelectedDay, adminSelectedMonth, adminSelectedYear);

        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Doanh thu " + d.thu + ", ngày " + d.ngayDayDu));

        LinearLayout mintBox = new LinearLayout(this);
        mintBox.setOrientation(LinearLayout.VERTICAL);
        mintBox.setBackgroundResource(R.drawable.bg_note_mint);
        mintBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        mintBox.addView(createKeyValueRow("Tiền cọc 30% qua VietQR", formatMoney(d.tienCocQR), false));
        mintBox.addView(createKeyValueRow("Tiền sân thu thêm tại quầy", formatMoney(d.tienTaiQuay), false));
        mintBox.addView(createKeyValueRow("Doanh thu nước & phụ kiện", formatMoney(d.tienDichVu), false));
        mintBox.addView(createKeyValueRow("Số đơn đã hoàn thành", d.soDonHoanThanh + " đơn", false));
        mintBox.addView(createKeyValueRow("TỔNG DOANH THU", formatMoney(d.getTongDoanhThu()), true));
        root.addView(mintBox);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
        AppCompatButton btnClose = createPrimaryPillButton("Đóng bảng kê");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAdminDatePicker() {
        DatePickerDialog dlg = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                adminSelectedDay = dayOfMonth;
                adminSelectedMonth = month + 1;
                adminSelectedYear = year;
                DataStore.DailyRevenueRecord rec = DataStore.getRevenueRecordForDate(
                        adminSelectedDay, adminSelectedMonth, adminSelectedYear);
                renderScreen();
                UiPopupHelper.showInfo(
                        DaviesArenaActivity.this,
                        "📅",
                        "TRA CỨU DOANH THU",
                        "Báo cáo " + rec.thu + ", ngày " + rec.ngayDayDu,
                        "Tổng doanh thu ngày: " + formatMoney(rec.getTongDoanhThu()) + "\n"
                                + "Số hóa đơn chi tiết: " + rec.danhSachHoaDon.size() + " hóa đơn."
                );
            }
        }, adminSelectedYear, adminSelectedMonth - 1, adminSelectedDay);
        dlg.show();
    }

    private void showAdminInvoiceReceiptModal(final DataStore.HoaDonChiTiet hd) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Phiếu Thu #" + hd.maHoaDon));

        LinearLayout mintBox = new LinearLayout(this);
        mintBox.setOrientation(LinearLayout.VERTICAL);
        mintBox.setBackgroundResource(R.drawable.bg_note_mint);
        mintBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        mintBox.addView(createKeyValueRow("Ngày giao dịch", hd.ngay, false));
        mintBox.addView(createKeyValueRow("Sân cầu lông", hd.tenSan, false));
        mintBox.addView(createKeyValueRow("Khung giờ chơi", hd.khungGio, false));
        mintBox.addView(createKeyValueRow("Khách hàng", hd.tenKhach + " (" + hd.sdtKhach + ")", false));
        mintBox.addView(createKeyValueRow("Nhân viên thu ngân", hd.nhanVienThu + " (" + hd.caTruc + ")", false));
        mintBox.addView(createKeyValueRow("Trạng thái",
                "HOAN_THANH".equals(hd.trangThai) ? "Đã tất toán 100%" : "Đã cọc 30% chờ chơi", false));
        root.addView(mintBox);

        root.addView(createFieldLabel("Chi tiết các khoản thu"));
        LinearLayout billBox = new LinearLayout(this);
        billBox.setOrientation(LinearLayout.VERTICAL);
        billBox.setBackgroundResource(R.drawable.bg_input_field_14);
        billBox.setPadding(dp(14), dp(10), dp(14), dp(10));
        billBox.addView(createKeyValueRow("[1] Tiền cọc 30% (VietQR)", formatMoney(hd.tienCocQR), false));
        billBox.addView(createKeyValueRow("[2] Tiền sân thu tại quầy", formatMoney(hd.tienThuTaiQuay), false));
        billBox.addView(createKeyValueRow("[3] Nước & phụ kiện", formatMoney(hd.tienDichVu), false));
        billBox.addView(createKeyValueRow("Chi tiết món", hd.chiTietDichVu, false));
        billBox.addView(createKeyValueRow("TỔNG CỘNG ĐÃ THU", formatMoney(hd.getTongThu()), true));
        root.addView(billBox);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();
        AppCompatButton btnClose = createPrimaryPillButton("Đóng phiếu thu");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private TextView createQuickFilterChip(String text, boolean active, boolean rightMargin, View.OnClickListener onClick) {
        TextView chip = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        if (rightMargin) lp.rightMargin = dp(6);
        chip.setLayoutParams(lp);
        chip.setGravity(Gravity.CENTER);
        chip.setBackgroundResource(active ? R.drawable.bg_pill_teal : R.drawable.bg_input_field_14);
        chip.setText(text);
        chip.setTextColor(active ? Color.WHITE : Color.parseColor("#065F46"));
        chip.setTextSize(11.5f);
        chip.setTypeface(null, Typeface.BOLD);
        chip.setOnClickListener(onClick);
        return chip;
    }

    private void showAdminStaffKpiModal(final NhanVienUyTin nv, int rank) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Hồ sơ KPI • Hạng " + rank));

        LinearLayout mintBox = new LinearLayout(this);
        mintBox.setOrientation(LinearLayout.VERTICAL);
        mintBox.setBackgroundResource(R.drawable.bg_note_mint);
        mintBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        mintBox.addView(createKeyValueRow("Họ và tên", nv.getHoTen(), false));
        mintBox.addView(createKeyValueRow("Ca làm việc", nv.getChucVu(), false));
        mintBox.addView(createKeyValueRow("Tổng lượt khách chấm", nv.getSoLuotDanhGia() + " lượt", false));
        mintBox.addView(createKeyValueRow("Điểm uy tín trung bình",
                String.format(Locale.getDefault(), "%.1f / 5.0 ⭐", nv.getDiemTrungBinh()), true));
        root.addView(mintBox);

        root.addView(createFieldLabel("Đánh giá gần nhất"));
        root.addView(createInputBox("“" + nv.getNhanXetGanNhat() + "” (" + nv.getSaoGanNhat() + "⭐)"));

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnReward = createPrimaryPillButton(
                nv.getDiemTrungBinh() >= 4.5 ? "🏅 Ghi nhận thưởng KPI tháng" : "📩 Gửi nhắc nhở cải thiện phục vụ");
        btnReward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (nv.getDiemTrungBinh() >= 4.5) {
                    UiPopupHelper.showSuccessWithIcon(
                            DaviesArenaActivity.this,
                            "🏅",
                            "KHEN THƯỞNG KPI",
                            "Đã ghi nhận thưởng nóng KPI!",
                            "Nhân viên " + nv.getHoTen() + " (Đạt " + String.format(Locale.getDefault(), "%.1f/5.0 ⭐", nv.getDiemTrungBinh())
                                    + ") đã được ghi nhận thưởng KPI xuất sắc trong tháng."
                    );
                } else {
                    UiPopupHelper.showWarningWithIcon(
                            DaviesArenaActivity.this,
                            "📩",
                            "NHẮC NHỞ CA TRỰC",
                            "Đã gửi nhắc nhở phục vụ!",
                            "Đã gửi thông báo chấn chỉnh tốc độ làm thủ tục và thái độ phục vụ tới nhân viên " + nv.getHoTen() + "."
                    );
                }
            }
        });
        root.addView(btnReward);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAdminComplaintModal(final DataStore.ReviewItem r) {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Xử lý khiếu nại khách hàng"));

        LinearLayout badBox = new LinearLayout(this);
        badBox.setOrientation(LinearLayout.VERTICAL);
        badBox.setBackgroundResource(R.drawable.bg_badge_bad);
        badBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        badBox.addView(createKeyValueRow("Nhân viên bị phản ánh", r.staffName, false));
        badBox.addView(createKeyValueRow("Khách hàng đánh giá", r.customerName + " (" + r.stars + "⭐)", false));
        badBox.addView(createKeyValueRow("Nội dung", r.comment, false));
        root.addView(badBox);

        root.addView(createFieldLabel("Biện pháp xử lý của Quản lý"));
        final EditText edtNote = new EditText(this);
        edtNote.setBackgroundResource(R.drawable.bg_input_field_14);
        edtNote.setPadding(dp(12), dp(10), dp(12), dp(10));
        edtNote.setText(r.adminNote.isEmpty()
                ? "Đã liên hệ xin lỗi khách & nhắc nhở nhân viên rút kinh nghiệm."
                : r.adminNote);
        edtNote.setTextColor(Color.parseColor("#1F2937"));
        edtNote.setTextSize(13.5f);
        root.addView(edtNote);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnResolve = createPrimaryPillButton("Xác nhận đã xử lý khiếu nại");
        btnResolve.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                r.resolved = true;
                r.adminNote = edtNote.getText().toString().trim();
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "🛡️",
                        "XỬ LÝ KHIẾU NẠI",
                        "Đã hoàn tất xử lý khiếu nại!",
                        "Phản ánh của khách hàng " + r.customerName + " đối với nhân viên " + r.staffName
                                + " đã được lưu biện pháp xử lý: “" + r.adminNote + "”."
                );
            }
        });
        root.addView(btnResolve);

        AppCompatButton btnClose = createOutlinePillButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAdminAddCourtModal() {
        final int newId = DataStore.listSan.size() + 1;
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Thêm sân cầu lông mới"));

        root.addView(createFieldLabel("Tên sân mới"));
        final EditText edtName = new EditText(this);
        edtName.setBackgroundResource(R.drawable.bg_input_field_14);
        edtName.setPadding(dp(12), dp(10), dp(12), dp(10));
        edtName.setText("Sân " + newId);
        edtName.setTextColor(Color.parseColor("#1F2937"));
        edtName.setTextSize(14f);
        root.addView(edtName);

        root.addView(createFieldLabel("Giá thuê mỗi giờ (VNĐ)"));
        final EditText edtPrice = createEditableNumberBox("80000");
        root.addView(edtPrice);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnAdd = createPrimaryPillButton("Tạo sân & Lưu SQL Server");
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = edtName.getText().toString().trim();
                if (name.isEmpty()) name = "Sân " + newId;
                int price = 80000;
                try {
                    price = Integer.parseInt(edtPrice.getText().toString().trim());
                } catch (NumberFormatException ignored) {}

                DataStore.listSan.add(new SanCauLong(newId, name, "Sân tiêu chuẩn mới", price, 5.0, "TRONG"));
                sqlHelper.addCourtAsync(name, price);
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "🏟️",
                        "THÊM SÂN CẦU LÔNG MỚI",
                        "Đã tạo " + name + " thành công!",
                        name + " với giá thuê " + formatMoney(price) + "/giờ đã được thêm vào sơ đồ sân và lưu vào bảng SAN_CAU_LONG (SQL Server)."
                );
            }
        });
        root.addView(btnAdd);

        AppCompatButton btnClose = createOutlinePillButton("Hủy");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showAdminAddServiceModal() {
        LinearLayout root = createModalContainer();
        root.addView(createModalTitle("Thêm mặt hàng dịch vụ mới"));

        root.addView(createFieldLabel("Tên nước uống / phụ kiện"));
        final EditText edtName = new EditText(this);
        edtName.setBackgroundResource(R.drawable.bg_input_field_14);
        edtName.setPadding(dp(12), dp(10), dp(12), dp(10));
        edtName.setHint("VD: Nước tăng lực Redbull");
        edtName.setText("Trà xanh Không Độ");
        edtName.setTextColor(Color.parseColor("#1F2937"));
        edtName.setTextSize(14f);
        root.addView(edtName);

        root.addView(createFieldLabel("Đơn giá bán (VNĐ)"));
        final EditText edtPrice = createEditableNumberBox("15000");
        root.addView(edtPrice);

        root.addView(createFieldLabel("Số lượng nhập kho ban đầu"));
        final EditText edtStock = createEditableNumberBox("35");
        root.addView(edtStock);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(root).create();

        AppCompatButton btnAdd = createPrimaryPillButton("Thêm vào kho & Lưu SQL Server");
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = edtName.getText().toString().trim();
                if (name.isEmpty()) {
                    UiPopupHelper.showWarning(DaviesArenaActivity.this, "Chưa nhập tên mặt hàng", "Vui lòng nhập tên nước uống hoặc phụ kiện cầu lông cần thêm vào kho!");
                    return;
                }
                int price = 15000;
                int stock = 30;
                try {
                    price = Integer.parseInt(edtPrice.getText().toString().trim());
                } catch (NumberFormatException ignored) {}
                try {
                    stock = Integer.parseInt(edtStock.getText().toString().trim());
                } catch (NumberFormatException ignored) {}

                int newId = DataStore.listDichVu.size() + 1;
                String icon = name.toLowerCase().contains("vợt") ? "🎾"
                        : (name.toLowerCase().contains("cầu") ? "🏸" : "🥤");
                String unit = icon.equals("🎾") ? "Cây" : (icon.equals("🏸") ? "Quả" : "Chai");

                DataStore.listDichVu.add(new DichVuKho(newId, name, price, unit, stock, icon));
                sqlHelper.addServiceAsync(name, price, unit, stock);
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showSuccessWithIcon(
                        DaviesArenaActivity.this,
                        "🧃",
                        "THÊM MẶT HÀNG MỚI",
                        "Đã thêm " + name + " vào kho!",
                        "Đơn giá: " + formatMoney(price) + "/" + unit + " • Tồn kho đầu: " + stock + " " + unit
                                + "\nĐã lưu trực tiếp vào bảng DICH_VU (SQL Server)."
                );
            }
        });
        root.addView(btnAdd);

        AppCompatButton btnClose = createOutlinePillButton("Hủy");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    // ==================== HELPER BUILDERS CHO GIAO DIỆN ĐỒNG BỘ 100% ====================

    private View buildCourtGridView(final boolean isCustomerMode) {
        LinearLayout gridWrapper = new LinearLayout(this);
        gridWrapper.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < DataStore.listSan.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i + 2 < DataStore.listSan.size()) {
                rowLp.bottomMargin = dp(12);
            }
            row.setLayoutParams(rowLp);

            row.addView(buildSingleCourtTile(DataStore.listSan.get(i), isCustomerMode, true));
            if (i + 1 < DataStore.listSan.size()) {
                row.addView(buildSingleCourtTile(DataStore.listSan.get(i + 1), isCustomerMode, false));
            } else {
                View spacer = new View(this);
                spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                row.addView(spacer);
            }
            gridWrapper.addView(row);
        }
        return gridWrapper;
    }

    private View buildSingleCourtTile(final SanCauLong court, final boolean isCustomerMode, boolean hasRightMargin) {
        FrameLayout tile = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(122), 1f);
        if (hasRightMargin) lp.rightMargin = dp(12);
        tile.setLayoutParams(lp);
        tile.setPadding(dp(14), dp(12), dp(14), dp(12));

        String st = court.getTrangThai();
        if ("TRONG".equals(st)) {
            if (isCustomerMode && court.getId() == selectedCourtId) {
                tile.setBackgroundResource(R.drawable.bg_court_free_sel);
            } else {
                tile.setBackgroundResource(R.drawable.bg_court_free);
            }
        } else if ("DA_DAT".equals(st)) {
            tile.setBackgroundResource(R.drawable.bg_court_booked);
        } else if ("DANG_CHOI".equals(st)) {
            tile.setBackgroundResource(R.drawable.bg_court_playing);
        } else {
            tile.setBackgroundResource(R.drawable.bg_court_maint);
        }

        if (isCustomerMode && !"TRONG".equals(st)) {
            tile.setAlpha(0.62f);
        }

        // Hình mờ vợt cầu lông 🏸 góc dưới phải giống .ct::after
        TextView tvWatermark = new TextView(this);
        FrameLayout.LayoutParams wmLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        wmLp.rightMargin = dp(-2);
        wmLp.bottomMargin = dp(-4);
        tvWatermark.setLayoutParams(wmLp);
        tvWatermark.setText("🏸");
        tvWatermark.setTextSize(34f);
        tvWatermark.setAlpha(0.25f);
        tile.addView(tvWatermark);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(court.getTenSan());
        tvName.setTextColor(Color.WHITE);
        tvName.setTextSize(17f);
        tvName.setTypeface(null, Typeface.BOLD);
        content.addView(tvName);

        TextView tvPrice = new TextView(this);
        tvPrice.setText(formatMoney(court.getGiaMoiGio()) + "/giờ");
        tvPrice.setTextColor(Color.parseColor("#F0FDF4"));
        tvPrice.setTextSize(12.5f);
        content.addView(tvPrice);

        TextView tvTag = new TextView(this);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = dp(6);
        tvTag.setLayoutParams(tagLp);
        tvTag.setBackgroundResource(R.drawable.bg_tag_translucent);
        tvTag.setPadding(dp(10), dp(3), dp(10), dp(3));
        tvTag.setText(getCourtStatusLabel(st));
        tvTag.setTextColor(Color.WHITE);
        tvTag.setTextSize(10.5f);
        tvTag.setTypeface(null, Typeface.BOLD);
        content.addView(tvTag);

        // Nếu ở màn Nhân viên và sân ĐANG CHƠI -> hiện đồng hồ đếm giây thực tế của từng sân
        if (!isCustomerMode && "DANG_CHOI".equals(st)) {
            TextView tvTimer = new TextView(this);
            tvTimer.setPadding(0, dp(5), 0, 0);
            tvTimer.setTextColor(Color.WHITE);
            tvTimer.setTextSize(16.5f);
            tvTimer.setTypeface(null, Typeface.BOLD);
            registerTimerView(tvTimer, court.getId());
            content.addView(tvTimer);
        }

        tile.addView(content);

        tile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isCustomerMode) {
                    if ("TRONG".equals(court.getTrangThai())) {
                        selectedCourtId = court.getId();
                        renderScreen();
                    } else if ("DANG_CHOI".equals(court.getTrangThai()) || "DA_DAT".equals(court.getTrangThai())) {
                        LichDatSan matched = null;
                        for (LichDatSan b : DataStore.listLichDat) {
                            if (b.getMaSan() == court.getId()
                                    && ("DANG_CHOI".equals(b.getTrangThai()) || "DA_COC".equals(b.getTrangThai()))) {
                                matched = b;
                                break;
                            }
                        }
                        if (matched != null) {
                            final LichDatSan targetBooking = matched;
                            UiPopupHelper.showSuccessWithAction(
                                    DaviesArenaActivity.this,
                                    "🥤",
                                    court.getTenSan().toUpperCase(),
                                    court.getTenSan() + " (" + getCourtStatusLabel(court.getTrangThai()) + ")",
                                    "Khung giờ: " + targetBooking.getKhungGio()
                                            + "\nNước & phụ kiện đã gọi: " + formatMoney(targetBooking.getTienDichVu())
                                            + "\nBạn có muốn gọi thêm nước uống, cầu lông hoặc thuê vợt giao ra " + court.getTenSan() + " không?",
                                    "🥤 Mở tab Gọi nước cho " + court.getTenSan(),
                                    0,
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            customerDrinkBookingId = targetBooking.getId();
                                            currentTab = 2;
                                            renderScreen();
                                        }
                                    }
                            );
                        } else {
                            UiPopupHelper.showWarningWithIcon(
                                    DaviesArenaActivity.this,
                                    "🏸",
                                    "SÂN ĐANG BẬN",
                                    court.getTenSan() + " hiện không trống",
                                    court.getTenSan() + " đang ở trạng thái: " + getCourtStatusLabel(court.getTrangThai())
                                            + ".\nVui lòng chọn các sân màu xanh lá (TRỐNG) để đặt lịch."
                            );
                        }
                    } else {
                        UiPopupHelper.showWarningWithIcon(
                                DaviesArenaActivity.this,
                                "🏸",
                                "SÂN ĐANG BẬN",
                                court.getTenSan() + " hiện không trống",
                                court.getTenSan() + " đang ở trạng thái: " + getCourtStatusLabel(court.getTrangThai())
                                        + ".\nVui lòng chọn các sân màu xanh lá (TRỐNG) để đặt lịch."
                        );
                    }
                } else {
                    handleStaffCourtClick(court);
                }
            }
        });

        return tile;
    }

    private View buildReviewCardView(DataStore.ReviewItem r, boolean showStaffHeader) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(r.stars <= 2 ? R.drawable.bg_review_bad : R.drawable.bg_review_good);
        card.setPadding(dp(16), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        String cleanStaff = (r.staffName == null || r.staffName.contains("\uFFFD"))
                ? "Nguyễn Văn Hùng" : r.staffName;
        String cleanReviewer = (r.customerName == null || r.customerName.contains("\uFFFD")
                || "Khách Hàng".equalsIgnoreCase(r.customerName.trim()))
                ? "Nguyễn Minh Khang" : r.customerName;
        String cleanComment = (r.comment == null || r.comment.contains("\uFFFD"))
                ? "Phục vụ nhiệt tình, sân sạch đẹp!" : r.comment;

        StringBuilder starsBuilder = new StringBuilder();
        for (int i = 0; i < r.stars; i++) {
            starsBuilder.append("★");
        }
        String starBadgeText = starsBuilder.toString() + " (" + r.stars + ".0)";

        if (showStaffHeader) {
            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvStaff = new TextView(this);
            tvStaff.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvStaff.setText("🧑‍💼 " + cleanStaff);
            tvStaff.setTextColor(Color.parseColor("#111827"));
            tvStaff.setTextSize(15f);
            tvStaff.setTypeface(null, Typeface.BOLD);
            topRow.addView(tvStaff);

            TextView tvStars = new TextView(this);
            tvStars.setBackgroundResource(r.stars <= 2 ? R.drawable.bg_badge_bad : R.drawable.bg_badge_gold);
            tvStars.setPadding(dp(10), dp(4), dp(10), dp(4));
            tvStars.setText(starBadgeText);
            tvStars.setTextColor(r.stars <= 2 ? Color.parseColor("#991B1B") : Color.parseColor("#B45309"));
            tvStars.setTextSize(12f);
            tvStars.setTypeface(null, Typeface.BOLD);
            topRow.addView(tvStars);
            card.addView(topRow);

            TextView tvReviewer = new TextView(this);
            tvReviewer.setText("👤 Khách hàng: " + cleanReviewer);
            tvReviewer.setTextColor(Color.parseColor("#4B5563"));
            tvReviewer.setTextSize(12.5f);
            tvReviewer.setTypeface(null, Typeface.BOLD);
            tvReviewer.setPadding(0, dp(4), 0, dp(2));
            card.addView(tvReviewer);
        } else {
            TextView tvStarsAndUser = new TextView(this);
            tvStarsAndUser.setText(starBadgeText + "  •  Khách: " + cleanReviewer);
            tvStarsAndUser.setTextColor( r.stars <= 2 ? Color.parseColor("#991B1B") : Color.parseColor("#065F46"));
            tvStarsAndUser.setTextSize(13f);
            tvStarsAndUser.setTypeface(null, Typeface.BOLD);
            card.addView(tvStarsAndUser);
        }

        TextView tvComment = new TextView(this);
        tvComment.setText("“" + cleanComment + "”");
        tvComment.setTextColor(Color.parseColor("#1F2937"));
        tvComment.setTextSize(14f);
        tvComment.setLineSpacing(dp(3), 1.0f);
        tvComment.setPadding(0, dp(4), 0, dp(4));
        card.addView(tvComment);

        if (r.chips != null && r.chips.length > 0) {
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setPadding(0, dp(4), 0, 0);
            for (String chipText : r.chips) {
                TextView chip = new TextView(this);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cLp.rightMargin = dp(6);
                chip.setLayoutParams(cLp);
                chip.setBackgroundResource(R.drawable.bg_badge_good);
                chip.setPadding(dp(10), dp(4), dp(10), dp(4));
                chip.setText("✓ " + chipText);
                chip.setTextColor(Color.parseColor("#065F46"));
                chip.setTextSize(11.5f);
                chip.setTypeface(null, Typeface.BOLD);
                chipRow.addView(chip);
            }
            card.addView(chipRow);
        }

        if (r.stars <= 2) {
            final DataStore.ReviewItem reviewRef = r;
            TextView tvWarn = new TextView(this);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wLp.topMargin = dp(6);
            tvWarn.setLayoutParams(wLp);
            if (r.resolved) {
                tvWarn.setBackgroundResource(R.drawable.bg_badge_good);
                tvWarn.setPadding(dp(10), dp(6), dp(10), dp(6));
                tvWarn.setText("✅ Quản lý đã xử lý: " + r.adminNote);
                tvWarn.setTextColor(Color.parseColor("#065F46"));
            } else {
                tvWarn.setBackgroundResource(R.drawable.bg_badge_bad);
                tvWarn.setPadding(dp(10), dp(6), dp(10), dp(6));
                tvWarn.setText(showStaffHeader
                        ? "⚠️ Cần xử lý khiếu nại (Chạm để xử lý)"
                        : "⚠️ Đánh giá cần rút kinh nghiệm phục vụ");
                tvWarn.setTextColor(Color.parseColor("#991B1B"));
            }
            tvWarn.setTextSize(12f);
            tvWarn.setTypeface(null, Typeface.BOLD);
            if (showStaffHeader) {
                card.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAdminComplaintModal(reviewRef);
                    }
                });
            }
            card.addView(tvWarn);
        }

        return card;
    }

    private LinearLayout createWhiteCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_soft_22);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout createKpiMiniCard(String label, String value, boolean rightMargin) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_soft_22);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightMargin) lp.rightMargin = dp(10);
        card.setLayoutParams(lp);

        TextView tvLbl = new TextView(this);
        tvLbl.setText(label);
        tvLbl.setTextColor(Color.parseColor("#6B7280"));
        tvLbl.setTextSize(12f);
        card.addView(tvLbl);

        TextView tvVal = new TextView(this);
        tvVal.setText(value);
        tvVal.setTextColor(Color.parseColor("#065F46"));
        tvVal.setTextSize(17.5f);
        tvVal.setTypeface(null, Typeface.BOLD);
        tvVal.setPadding(0, dp(4), 0, 0);
        card.addView(tvVal);
        return card;
    }

    private LinearLayout createColoredStatBox(String number, String label, int bgRes, boolean rightMargin) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundResource(bgRes);
        box.setPadding(dp(4), dp(10), dp(4), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightMargin) lp.rightMargin = dp(8);
        box.setLayoutParams(lp);

        TextView tvNum = new TextView(this);
        tvNum.setText(number);
        tvNum.setTextColor(Color.WHITE);
        tvNum.setTextSize(20f);
        tvNum.setTypeface(null, Typeface.BOLD);
        box.addView(tvNum);

        TextView tvLbl = new TextView(this);
        tvLbl.setText(label);
        tvLbl.setTextColor(Color.WHITE);
        tvLbl.setTextSize(11f);
        tvLbl.setTypeface(null, Typeface.BOLD);
        box.addView(tvLbl);
        return box;
    }

    private TextView createSectionHeading(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#1F2937"));
        tv.setTextSize(16f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(4), dp(8), dp(4), dp(8));
        return tv;
    }

    private TextView createFieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#6B7280"));
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(8), 0, dp(4));
        return tv;
    }

    private TextView createInputBox(String text) {
        TextView tv = new TextView(this);
        tv.setBackgroundResource(R.drawable.bg_input_field_14);
        tv.setPadding(dp(12), dp(11), dp(12), dp(11));
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#1F2937"));
        tv.setTextSize(14f);
        return tv;
    }

    private EditText createEditableNumberBox(String text) {
        EditText edt = new EditText(this);
        edt.setBackgroundResource(R.drawable.bg_input_field_14);
        edt.setPadding(dp(12), dp(10), dp(12), dp(10));
        edt.setInputType(InputType.TYPE_CLASS_NUMBER);
        edt.setText(text);
        edt.setTextColor(Color.parseColor("#1F2937"));
        edt.setTextSize(14f);
        return edt;
    }

    private Spinner createStyledSpinner(ArrayList<String> items, int selectedIdx, AdapterView.OnItemSelectedListener listener) {
        Spinner sp = new Spinner(this);
        sp.setBackgroundResource(R.drawable.bg_input_field_14);
        sp.setPadding(dp(8), dp(4), dp(8), dp(4));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(adapter);
        if (selectedIdx >= 0 && selectedIdx < items.size()) {
            sp.setSelection(selectedIdx, false);
        }
        sp.setOnItemSelectedListener(listener);
        return sp;
    }

    private TextView createMintNote(String text) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        tv.setLayoutParams(lp);
        tv.setBackgroundResource(R.drawable.bg_note_mint);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#4B5563"));
        tv.setTextSize(12f);
        return tv;
    }

    private LinearLayout createKeyValueRow(String key, String value, boolean highlightBig) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));

        TextView tvKey = new TextView(this);
        tvKey.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvKey.setText(key);
        tvKey.setTextColor(Color.parseColor("#1F2937"));
        tvKey.setTextSize(13.5f);

        TextView tvVal = new TextView(this);
        tvVal.setText(value);
        tvVal.setTypeface(null, Typeface.BOLD);
        if (highlightBig) {
            tvVal.setTextColor(Color.parseColor("#065F46"));
            tvVal.setTextSize(20f);
        } else {
            tvVal.setTextColor(Color.parseColor("#1F2937"));
            tvVal.setTextSize(14f);
        }

        row.addView(tvKey);
        row.addView(tvVal);
        return row;
    }

    private AppCompatButton createPrimaryPillButton(String text) {
        AppCompatButton btn = new AppCompatButton(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(8);
        btn.setLayoutParams(lp);
        btn.setBackgroundResource(R.drawable.bg_pill_teal);
        btn.setStateListAnimator(null);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(14f);
        btn.setTypeface(null, Typeface.BOLD);
        return btn;
    }

    private AppCompatButton createOutlinePillButton(String text) {
        AppCompatButton btn = new AppCompatButton(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        btn.setLayoutParams(lp);
        btn.setBackgroundResource(R.drawable.bg_btn_outline_emerald);
        btn.setStateListAnimator(null);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextColor(Color.parseColor("#065F46"));
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        return btn;
    }

    private AppCompatButton createRedPillButton(String text) {
        AppCompatButton btn = new AppCompatButton(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(8);
        btn.setLayoutParams(lp);
        btn.setBackgroundResource(R.drawable.bg_btn_red_pill);
        btn.setStateListAnimator(null);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(14f);
        btn.setTypeface(null, Typeface.BOLD);
        return btn;
    }

    private AppCompatButton createAmberPillButton(String text) {
        AppCompatButton btn = new AppCompatButton(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(8);
        btn.setLayoutParams(lp);
        btn.setBackgroundResource(R.drawable.bg_btn_amber_pill);
        btn.setStateListAnimator(null);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(14f);
        btn.setTypeface(null, Typeface.BOLD);
        return btn;
    }

    private TextView createStatusPill(String label, String status) {
        TextView tv = new TextView(this);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setText(label);
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);

        if ("TRONG".equals(status) || "DA_COC".equals(status)) {
            tv.setBackgroundResource(R.drawable.bg_badge_good);
            tv.setTextColor(Color.parseColor("#065F46"));
        } else if ("CHO_DUYET".equals(status) || "DA_DAT".equals(status)) {
            tv.setBackgroundResource(R.drawable.bg_badge_gold);
            tv.setTextColor(Color.parseColor("#92400E"));
        } else if ("DANG_CHOI".equals(status)) {
            tv.setBackgroundResource(R.drawable.bg_badge_bad);
            tv.setTextColor(Color.parseColor("#991B1B"));
        } else if ("HOAN_THANH".equals(status)) {
            tv.setBackgroundResource(R.drawable.bg_circle_pastel_blue);
            tv.setTextColor(Color.parseColor("#3730A3"));
        } else {
            tv.setBackgroundResource(R.drawable.bg_card_soft_22);
            tv.setTextColor(Color.parseColor("#4B5563"));
        }
        return tv;
    }

    private LinearLayout createModalContainer() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(20), dp(20), dp(20), dp(20));
        return root;
    }

    private TextView createModalTitle(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#1F2937"));
        tv.setTextSize(19f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private SanCauLong getCourtById(int id) {
        for (SanCauLong s : DataStore.listSan) {
            if (s.getId() == id) return s;
        }
        return DataStore.listSan.get(0);
    }

    private int countPendingDeposits() {
        int c = 0;
        for (LichDatSan b : DataStore.listLichDat) {
            if ("CHO_DUYET".equals(b.getTrangThai())) c++;
        }
        return c;
    }

    private String getCourtStatusLabel(String st) {
        if ("TRONG".equals(st)) return "TRỐNG";
        if ("DA_DAT".equals(st)) return "ĐÃ ĐẶT CỌC 30%";
        if ("DANG_CHOI".equals(st)) return "ĐANG CHƠI";
        return "BẢO TRÌ";
    }

    private String getBookingStatusLabel(String st) {
        if ("CHO_DUYET".equals(st)) return "Chờ xác nhận cọc";
        if ("DA_COC".equals(st)) return "Đã cọc 30%";
        if ("DANG_CHOI".equals(st)) return "Đang chơi";
        if ("HOAN_THANH".equals(st)) return "Hoàn thành (Đã Check-out)";
        return "Đã hủy (hoàn cọc)";
    }

    private int getServiceDrawableRes(String name) {
        String lower = name.toLowerCase();
        if (lower.contains("suối") || lower.contains("aquafina")) {
            return R.drawable.img_item_water;
        } else if (lower.contains("revive") || lower.contains("chanh")) {
            return R.drawable.img_item_revive;
        } else if (lower.contains("cầu")) {
            return R.drawable.img_item_shuttlecock;
        } else {
            return R.drawable.img_item_racket;
        }
    }

    private String formatMoney(int amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.') + "đ";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
