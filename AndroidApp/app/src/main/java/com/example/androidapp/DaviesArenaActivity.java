package com.example.androidapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.cardview.widget.CardView;

import com.example.androidapp.model.DataStore;
import com.example.androidapp.model.DichVuKho;
import com.example.androidapp.model.LichDatSan;
import com.example.androidapp.model.NhanVienUyTin;
import com.example.androidapp.model.ReportExportHelper;
import com.example.androidapp.model.SanCauLong;
import com.example.androidapp.model.SqlServerHelper;
import com.example.androidapp.model.VietQrGenerator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Màn hình điều hành trung tâm Davies Arena (Native Android Java + XML + SQL Server)
 * Bám sát 100% thiết kế mẫu Davies Arena (1).html và Báo cáo quy trình 12 mục (O2O).
 */
public class DaviesArenaActivity extends AppCompatActivity {

    public final SqlServerHelper sqlHelper = new SqlServerHelper();
    private AdminPanelRenderer adminRenderer;

    public String currentRole = "CUSTOMER"; // CUSTOMER, STAFF, ADMIN
    public String currentUserName = "Nguyễn Minh Khang";
    private int currentTab = 0;

    // State: Khách hàng (Role 1)
    private int selectedCourtId = 1;
    private String selectedDateIso;
    private int selectedFromHour = 18;
    private int selectedToHour = 20;
    private boolean recurringBooking = false;
    private int recurringWeeks = 4;
    public String voucherInputCode = "";
    public int customerListSubTab = 1; // 0 = Đang chơi, 1 = Sắp tới, 2 = Đã hoàn thành
    private int customerShopCourtId = -1;
    private String customerShopCat = "all"; // all, drink, gear
    private final Map<Integer, Integer> customerCart = new LinkedHashMap<>();
    private final List<String> customerQuickNotes = new ArrayList<>();
    private String customerCustomNote = "";
    private String customerPayMode = "BILL"; // BILL hoặc QR
    private int customerWeekModalDayIdx = 0;
    private int splitPeopleCount = 2;

    // State: Nhân viên (Role 2)
    public int currentStaffIdx = 0;
    private String staffShiftDateIso;
    private boolean staffOnlyMyShifts = false;
    private int selectedCashierIdx = 0;

    // State: Chủ sân / Quản lý (Role 3)
    public int adminRevSubTab = 0;   // 0 = Doanh thu, 1 = Báo cáo, 2 = Nhật ký
    public String adminSelectedDateIso;
    public String adminInvoiceFilter = "all"; // all, coc, counter, svc, walk
    public boolean pendingScrollToInvoices = false;
    public int adminRankSubTab = 0;  // 0 = Bảng xếp hạng, 1 = Xếp ca nhân viên
    public int adminShiftDayIdx = 0; // 0..6 (T2..CN)
    public int adminCourtSubTab = 0; // 0 = Sân, 1 = Giá giờ, 2 = Khuyến mãi

    // Views
    private FrameLayout rootArenaContainer, layoutHeaderCurved, btnHeaderBell;
    private View viewBottomMask, viewBottomBarBg;
    private TextView tvHeaderTitle, tvHeaderSub, tvHeaderGlass;
    private TextView tvHeaderBellBadge, btnHeaderDemoSwitch, btnHeaderTheme, btnHeaderLogout;
    public LinearLayout containerDynamicBody;
    public ScrollView scrollMainContent;

    private FrameLayout navSlot0, navSlot1, navSlot2, navSlot3;
    private FrameLayout navBubbleWrap0, navBubbleWrap1, navBubbleWrap2, navBubbleWrap3;
    private ImageView ivBubble0, ivBubble1, ivBubble2, ivBubble3;
    private ImageView ivIcon0, ivIcon1, ivIcon2, ivIcon3;
    private TextView navLabel0, navLabel1, navLabel2, navLabel3, navBadge1;

    // Live 1-second timer cho các sân Đang chơi
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final ArrayList<TextView> activeTimerViews = new ArrayList<>();
    private final Map<TextView, Long> activeTimerStartMap = new HashMap<>();
    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            for (TextView tv : activeTimerViews) {
                if (tv != null) {
                    Long t0 = activeTimerStartMap.get(tv);
                    if (t0 == null || t0 <= 0L) t0 = DataStore.startTimeSan3;
                    long sec = Math.max(0, (now - t0) / 1000L);
                    tv.setText(String.format(Locale.US, "%02d:%02d:%02d",
                            sec / 3600, (sec / 60) % 60, sec % 60));
                }
            }
            checkAutoReminders();
            timerHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_davies_arena);

        SharedPreferences prefs = getSharedPreferences("davies_prefs", MODE_PRIVATE);
        DataStore.isDarkMode = prefs.getBoolean("dark_mode", false);

        DataStore.initIfEmpty();
        adminRenderer = new AdminPanelRenderer(this);

        String today = DataStore.getRealTodayIso();
        selectedDateIso = today;
        staffShiftDateIso = today;
        adminSelectedDateIso = today;
        customerWeekModalDayIdx = DataStore.getMondayDayIndex(today);
        adminShiftDayIdx = DataStore.getMondayDayIndex(today);

        Intent intent = getIntent();
        if (intent != null) {
            String roleExtra = intent.getStringExtra("USER_ROLE");
            String nameExtra = intent.getStringExtra("USER_NAME");
            String phoneExtra = intent.getStringExtra("USER_PHONE");
            if (roleExtra != null) currentRole = roleExtra;
            if (nameExtra != null && !nameExtra.trim().isEmpty()) {
                currentUserName = nameExtra.contains("\uFFFD") ? "Nguyễn Minh Khang" : nameExtra.trim();
            }
            if ("CUSTOMER".equalsIgnoreCase(currentRole)) {
                DataStore.currentCustomerName = currentUserName;
                if (phoneExtra != null && !phoneExtra.trim().isEmpty()) {
                    DataStore.currentCustomerPhone = phoneExtra.trim();
                    Integer savedPts = DataStore.vipPointsByPhone.get(DataStore.currentCustomerPhone);
                    if (savedPts != null) {
                        DataStore.customerVipPoints = savedPts;
                    }
                }
            } else if ("STAFF".equalsIgnoreCase(currentRole)) {
                for (int i = 0; i < DataStore.listNhanVien.size(); i++) {
                    if (DataStore.listNhanVien.get(i).getHoTen().equalsIgnoreCase(currentUserName)) {
                        currentStaffIdx = i;
                        selectedCashierIdx = i;
                        break;
                    }
                }
            }
        }

        for (SanCauLong s : DataStore.listSan) {
            if (!"BAO_TRI".equals(s.getTrangThai())) {
                selectedCourtId = s.getId();
                if ("TRONG".equals(s.getTrangThai())) break;
            }
        }

        initViews();
        setupHeaderAndNavActions();
        renderScreen();
        timerHandler.post(timerRunnable);

        // Đồng bộ chiều ĐỌC từ Microsoft SQL Server (BadmintonDB -> App) để giữ nguyên dữ liệu sau khi tắt máy ảo/tắt app
        sqlHelper.syncAllFromServerAsync(new SqlServerHelper.SyncCallback() {
            @Override
            public void onSynced(boolean success) {
                if (success && !isFinishing() && !isDestroyed()) {
                    renderScreen();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        timerHandler.removeCallbacks(timerRunnable);
    }

    private void initViews() {
        rootArenaContainer = findViewById(R.id.rootArenaContainer);
        scrollMainContent = findViewById(R.id.scrollMainContent);
        layoutHeaderCurved = findViewById(R.id.layoutHeaderCurved);
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        tvHeaderSub = findViewById(R.id.tvHeaderSub);
        tvHeaderGlass = findViewById(R.id.tvHeaderGlass);
        btnHeaderBell = findViewById(R.id.btnHeaderBell);
        tvHeaderBellBadge = findViewById(R.id.tvHeaderBellBadge);
        btnHeaderDemoSwitch = findViewById(R.id.btnHeaderDemoSwitch);
        btnHeaderTheme = findViewById(R.id.btnHeaderTheme);
        btnHeaderLogout = findViewById(R.id.btnHeaderLogout);
        containerDynamicBody = findViewById(R.id.containerDynamicBody);

        viewBottomMask = findViewById(R.id.viewBottomMask);
        viewBottomBarBg = findViewById(R.id.viewBottomBarBg);

        navSlot0 = findViewById(R.id.navSlot0);
        navSlot1 = findViewById(R.id.navSlot1);
        navSlot2 = findViewById(R.id.navSlot2);
        navSlot3 = findViewById(R.id.navSlot3);

        navBubbleWrap0 = findViewById(R.id.navBubbleWrap0);
        navBubbleWrap1 = findViewById(R.id.navBubbleWrap1);
        navBubbleWrap2 = findViewById(R.id.navBubbleWrap2);
        navBubbleWrap3 = findViewById(R.id.navBubbleWrap3);

        ivBubble0 = findViewById(R.id.ivBubble0);
        ivBubble1 = findViewById(R.id.ivBubble1);
        ivBubble2 = findViewById(R.id.ivBubble2);
        ivBubble3 = findViewById(R.id.ivBubble3);

        ivIcon0 = findViewById(R.id.ivIcon0);
        ivIcon1 = findViewById(R.id.ivIcon1);
        ivIcon2 = findViewById(R.id.ivIcon2);
        ivIcon3 = findViewById(R.id.ivIcon3);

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
                DataStore.isDarkMode = !DataStore.isDarkMode;
                getSharedPreferences("davies_prefs", MODE_PRIVATE)
                        .edit().putBoolean("dark_mode", DataStore.isDarkMode).apply();
                renderScreen();
            }
        });

        btnHeaderDemoSwitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDemoRoleSwitcherModal();
            }
        });

        btnHeaderBell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ("STAFF".equals(currentRole)) {
                    showStaffOrdersAndExtensionsModal();
                } else if ("CUSTOMER".equals(currentRole)) {
                    showRoleInboxModal("CUSTOMER", "Hộp thư thông báo");
                } else {
                    showRoleInboxModal("ADMIN", "Thông báo quản lý");
                }
            }
        });

        View.OnClickListener tabClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int idx = 0;
                if (v == navSlot1) idx = 1;
                else if (v == navSlot2) idx = 2;
                else if (v == navSlot3) idx = 3;
                switchTab(idx);
            }
        };
        navSlot0.setOnClickListener(tabClick);
        navSlot1.setOnClickListener(tabClick);
        navSlot2.setOnClickListener(tabClick);
        navSlot3.setOnClickListener(tabClick);
    }

    public void switchTab(int tabIdx) {
        currentTab = tabIdx;
        renderScreen();
        scrollMainContent.smoothScrollTo(0, 0);
    }

    // ==================== THEME COLORS & RENDER CORE ====================

    public int colBg() {
        return DataStore.isDarkMode ? Color.parseColor("#0E1A17") : Color.parseColor("#EEF4F3");
    }

    public int colCard() {
        return DataStore.isDarkMode ? Color.parseColor("#16241F") : Color.WHITE;
    }

    public int colInk() {
        return DataStore.isDarkMode ? Color.parseColor("#E6F2EF") : Color.parseColor("#1F2937");
    }

    public int colMut() {
        return DataStore.isDarkMode ? Color.parseColor("#9DB5AF") : Color.parseColor("#6B7280");
    }

    public int colBig() {
        return DataStore.isDarkMode ? Color.parseColor("#6EE7B7") : Color.parseColor("#065F46");
    }

    public int colMintBg() {
        return DataStore.isDarkMode ? Color.parseColor("#12302A") : Color.parseColor("#F0FDF9");
    }

    public int colInputBg() {
        return DataStore.isDarkMode ? Color.parseColor("#1C2E29") : Color.WHITE;
    }

    public int colBorder() {
        return DataStore.isDarkMode ? Color.parseColor("#2F4A43") : Color.parseColor("#D1E5E0");
    }

    public void renderScreen() {
        activeTimerViews.clear();
        activeTimerStartMap.clear();
        containerDynamicBody.removeAllViews();

        // Áp dụng chế độ Sáng / Tối cho nền chính & thanh Bottom Nav
        rootArenaContainer.setBackgroundColor(colBg());
        viewBottomMask.setBackgroundColor(colBg());
        btnHeaderTheme.setText(DataStore.isDarkMode ? "☀️" : "🌙");

        GradientDrawable barDrawable = new GradientDrawable();
        barDrawable.setColor(colCard());
        barDrawable.setCornerRadius(dp(28));
        barDrawable.setStroke(dp(1), DataStore.isDarkMode ? Color.parseColor("#263F39") : Color.parseColor("#E2ECE9"));
        viewBottomBarBg.setBackground(barDrawable);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Window window = getWindow();
            window.setStatusBarColor(Color.parseColor("#0D9488"));
            window.setNavigationBarColor(colBg());
        }

        updateHeaderBellBadge();
        updateBottomNavForRole();

        if ("CUSTOMER".equals(currentRole)) {
            if (currentTab == 0) renderCustomerBookTab();
            else if (currentTab == 1) renderCustomerListTab();
            else if (currentTab == 2) renderCustomerShopTab();
            else renderCustomerAccountTab();
        } else if ("STAFF".equals(currentRole)) {
            if (currentTab == 0) renderStaffMapTab();
            else if (currentTab == 1) renderStaffPendingDepositTab();
            else if (currentTab == 2) renderStaffShiftTab();
            else renderStaffReputationTab();
        } else {
            if (currentTab == 0) adminRenderer.renderAdminRevenueRoot();
            else if (currentTab == 1) adminRenderer.renderAdminRankAndShiftRoot();
            else if (currentTab == 2) adminRenderer.renderAdminCourtAndPromoRoot();
            else adminRenderer.renderAdminInventoryTab();
        }
    }

    private void updateHeaderBellBadge() {
        int count = DataStore.countUnreadNotes(currentRole);
        if ("STAFF".equals(currentRole)) {
            for (DataStore.DonGoiDichVu o : DataStore.listDonDichVu) {
                if ("WAIT".equals(o.trangThai)) count++;
            }
            for (DataStore.YeuCauGiaHan e : DataStore.listGiaHan) {
                if ("WAIT".equals(e.status)) count++;
            }
            count += DataStore.countUnreadChatFor("STAFF");
        } else if ("CUSTOMER".equals(currentRole)) {
            count += DataStore.countUnreadChatFor("CUSTOMER");
        }

        if (count > 0) {
            tvHeaderBellBadge.setText(String.valueOf(count));
            tvHeaderBellBadge.setVisibility(View.VISIBLE);
        } else {
            tvHeaderBellBadge.setVisibility(View.GONE);
        }
    }

    private void updateBottomNavForRole() {
        int[] iconRes;
        String[] labels;
        if ("CUSTOMER".equals(currentRole)) {
            iconRes = new int[]{R.drawable.ic_nav_court, R.drawable.ic_nav_cal, R.drawable.ic_nav_drink, R.drawable.ic_nav_user};
            labels = new String[]{"Đặt sân", "Lịch của tôi", "Gọi nước", "Tài khoản"};
        } else if ("STAFF".equals(currentRole)) {
            iconRes = new int[]{R.drawable.ic_nav_court, R.drawable.ic_nav_money, R.drawable.ic_nav_clock, R.drawable.ic_nav_star};
            labels = new String[]{"Sơ đồ sân", "Duyệt cọc", "Ca trực", "Uy tín"};
        } else {
            iconRes = new int[]{R.drawable.ic_nav_chart, R.drawable.ic_nav_cup, R.drawable.ic_nav_set, R.drawable.ic_nav_box};
            labels = new String[]{"Doanh thu", "Xếp hạng", "Sân & Giá", "Kho"};
        }

        FrameLayout[] wraps = {navBubbleWrap0, navBubbleWrap1, navBubbleWrap2, navBubbleWrap3};
        ImageView[] bubIcons = {ivBubble0, ivBubble1, ivBubble2, ivBubble3};
        ImageView[] rawIcons = {ivIcon0, ivIcon1, ivIcon2, ivIcon3};
        TextView[] rawLabels = {navLabel0, navLabel1, navLabel2, navLabel3};

        for (int i = 0; i < 4; i++) {
            bubIcons[i].setImageResource(iconRes[i]);
            rawIcons[i].setImageResource(iconRes[i]);
            rawIcons[i].setColorFilter(colMut());
            rawLabels[i].setText(labels[i]);
            rawLabels[i].setTextColor(colInk());

            if (i == currentTab) {
                wraps[i].setVisibility(View.VISIBLE);
                wraps[i].setScaleX(0.85f);
                wraps[i].setScaleY(0.85f);
                wraps[i].animate().scaleX(1f).scaleY(1f).setDuration(220).start();
                rawIcons[i].setVisibility(View.GONE);
                rawLabels[i].setVisibility(View.VISIBLE);
            } else {
                wraps[i].setVisibility(View.GONE);
                rawIcons[i].setVisibility(View.VISIBLE);
                rawLabels[i].setVisibility(View.GONE);
            }
        }

        int pendCount = countPendingDeposits();
        if ("STAFF".equals(currentRole) && pendCount > 0 && currentTab != 1) {
            navBadge1.setText(String.valueOf(pendCount));
            navBadge1.setVisibility(View.VISIBLE);
        } else {
            navBadge1.setVisibility(View.GONE);
        }
    }

    public void setHeaderContent(String title, String subtitle, String glassNote) {
        tvHeaderTitle.setText(title);
        tvHeaderSub.setText(subtitle);
        if (glassNote != null && !glassNote.isEmpty()) {
            tvHeaderGlass.setText(glassNote);
            tvHeaderGlass.setVisibility(View.VISIBLE);
        } else {
            tvHeaderGlass.setVisibility(View.GONE);
        }
    }

    public void registerTimerView(TextView tv, long startMs) {
        long validStart = startMs > 0 ? startMs : System.currentTimeMillis();
        long sec = Math.max(0, (System.currentTimeMillis() - validStart) / 1000L);
        tv.setText(String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60));
        activeTimerViews.add(tv);
        activeTimerStartMap.put(tv, validStart);
    }

    // ==================== CHUYỂN VAI TRÒ DEMO & NHẮC LỊCH TỰ ĐỘNG ====================

    private void showDemoRoleSwitcherModal() {
        LinearLayout root = createModalRoot("Chuyển nhanh vai trò (Demo)");
        final AlertDialog dlg = createBottomModal(root);

        String[][] roles = {
                {"AUTH", "🔐 Màn hình đăng nhập"},
                {"CUSTOMER", "🏸 Khách hàng (" + DataStore.currentCustomerName + ")"},
                {"STAFF", "👨‍💼 Nhân viên trực quầy (" + DataStore.listNhanVien.get(currentStaffIdx).getHoTen() + ")"},
                {"ADMIN", "👑 Chủ sân / Quản lý"}
        };

        for (final String[] r : roles) {
            AppCompatButton b = createOutlineButton(r[1]);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                    if ("AUTH".equals(r[0])) {
                        startActivity(new Intent(DaviesArenaActivity.this, LoginActivity.class));
                        finish();
                        return;
                    }
                    currentRole = r[0];
                    if ("CUSTOMER".equals(currentRole)) {
                        currentUserName = DataStore.currentCustomerName;
                    } else if ("STAFF".equals(currentRole)) {
                        currentUserName = DataStore.listNhanVien.get(currentStaffIdx).getHoTen();
                    } else {
                        currentUserName = "Chủ sân / Quản lý";
                    }
                    currentTab = 0;
                    renderScreen();
                    scrollMainContent.smoothScrollTo(0, 0);
                }
            });
            root.addView(b);
        }

        AppCompatButton btnClose = createPrimaryButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void checkAutoReminders() {
        String today = DataStore.getRealTodayIso();
        int curHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        long now = System.currentTimeMillis();

        for (LichDatSan b : DataStore.listLichDat) {
            if ("DA_COC".equals(b.getTrangThai()) && today.equals(b.getNgayIso()) && !b.isRemindedBeforePlay()) {
                int diffH = b.getGioTu() - curHour;
                if (diffH >= 0 && diffH <= 2) {
                    b.setRemindedBeforePlay(true);
                    if (DataStore.belongsToCurrentCustomer(b)) {
                        notifyRoleWithPush("CUSTOMER", "Sắp đến giờ chơi",
                                b.getTenSan() + " lúc " + String.format(Locale.US, "%02d:00", b.getGioTu()));
                    }
                }
            }
            if ("DANG_CHOI".equals(b.getTrangThai()) && !b.isWarnedEndingSoon() && b.getStartTimeMillis() > 0) {
                long totalPlayMs = (b.getSoGio() * 60L + b.getPhutGiaHan()) * 60_000L;
                long remainMs = (b.getStartTimeMillis() + totalPlayMs) - now;
                if (remainMs <= 10 * 60_000L) {
                    b.setWarnedEndingSoon(true);
                    if (!b.isLaKhachVangLai() || DataStore.belongsToCurrentCustomer(b)) {
                        notifyRoleWithPush("CUSTOMER", "Sân sắp hết giờ",
                                b.getTenSan() + " còn khoảng 10 phút giờ chơi.");
                    }
                    notifyRoleWithPush("STAFF", "Sân sắp hết giờ",
                            b.getTenSan() + " còn khoảng 10 phút giờ chơi.");
                }
            }
        }
    }

    public void notifyRoleWithPush(String role, String title, String msg) {
        DataStore.pushNotification(role, title, msg);
        if (role.equalsIgnoreCase(currentRole)) {
            ReportExportHelper.postSystemNotification(this, title, msg);
            updateHeaderBellBadge();
        }
    }

    public String getRoleLabelVi() {
        if ("ADMIN".equals(currentRole)) return "Chủ sân / Quản lý";
        if ("STAFF".equals(currentRole)) return "Nhân viên trực quầy";
        return "Khách hàng";
    }

    // ==================== ROLE 1: KHÁCH HÀNG (4 TABS) ====================

    /**
     * Tab 0 Khách hàng: Đặt sân + Lưới 16 khung giờ + Đặt cố định tuần + Mã giảm giá + Danh sách chờ + VietQR thật
     */
    private void renderCustomerBookTab() {
        setHeaderContent("Bạn muốn chơi\nsân nào?",
                "Davies Arena • cọc 30% qua VietQR",
                "🔎 Chọn sân, ngày và khung giờ bên dưới");

        // 1. Thẻ lưới 6 sân
        LinearLayout gridCard = createCard();
        gridCard.addView(buildCourtGridView(true));
        containerDynamicBody.addView(gridCard);

        // 2. Thẻ chọn ngày, khung giờ 06:00-21:00, cố định tuần, voucher & tính tiền
        final SanCauLong selCourt = DataStore.findCourtById(selectedCourtId);
        final ArrayList<DataStore.PlanSession> plan = DataStore.buildPlanSessions(
                selectedCourtId, selectedDateIso, selectedFromHour, selectedToHour,
                voucherInputCode, recurringBooking, recurringWeeks);
        final DataStore.PlanSession p0 = plan.get(0);
        final DataStore.PriceQuote q = p0.quote;
        final ArrayList<DataStore.PlanSession> okSessions = new ArrayList<>();
        for (DataStore.PlanSession ps : plan) {
            if (ps.available) okSessions.add(ps);
        }

        LinearLayout formCard = createCard();
        formCard.addView(createFieldLabel("Ngày chơi"));
        TextView tvDateBtn = createSelectorBox("📅  " + DataStore.formatIsoToVN(selectedDateIso));
        tvDateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openIsoDatePicker(selectedDateIso, true, new IsoDateCallback() {
                    @Override
                    public void onPicked(String iso) {
                        selectedDateIso = iso;
                        renderScreen();
                    }
                });
            }
        });
        formCard.addView(tvDateBtn);

        // Lưới 16 khung giờ 06:00 - 21:00 (4 cột giống .slots trong mẫu HTML)
        formCard.addView(createFieldLabel("Chọn khung giờ (" + selCourt.getTenSan() + ")"));
        GridLayout slotGrid = new GridLayout(this);
        slotGrid.setColumnCount(4);
        slotGrid.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < 16; i++) {
            final int h = 6 + i;
            final boolean isBusy = DataStore.isHourBusy(selectedCourtId, selectedDateIso, h, -1);
            final boolean isSelected = (h >= selectedFromHour && h < selectedToHour);

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(4), dp(7), dp(4), dp(7));

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.columnSpec = GridLayout.spec(i % 4, 1f);
            glp.setMargins(dp(3), dp(3), dp(3), dp(3));
            cell.setLayoutParams(glp);

            GradientDrawable cellBg = new GradientDrawable();
            cellBg.setCornerRadius(dp(12));
            if (isBusy) {
                cellBg.setColor(DataStore.isDarkMode ? Color.parseColor("#25302E") : Color.parseColor("#E5E7EB"));
                cellBg.setStroke(dp(1), colBorder());
            } else if (isSelected) {
                cellBg.setColor(Color.parseColor("#10B981"));
                cellBg.setStroke(dp(1), Color.parseColor("#059669"));
            } else {
                cellBg.setColor(colInputBg());
                cellBg.setStroke(dp(1), colBorder());
            }
            cell.setBackground(cellBg);

            TextView tvH = new TextView(this);
            tvH.setText(String.format(Locale.US, "%02d:00", h));
            tvH.setTextSize(12.5f);
            tvH.setTypeface(null, Typeface.BOLD);
            tvH.setTextColor(isBusy ? Color.parseColor("#9CA3AF") : (isSelected ? Color.WHITE : colInk()));
            cell.addView(tvH);

            int hrPrice = DataStore.getHourPrice(selCourt, selectedDateIso, h);
            TextView tvSub = new TextView(this);
            tvSub.setText(isBusy ? "kín" : (hrPrice / 1000) + "k");
            tvSub.setTextSize(9.8f);
            tvSub.setTextColor(isBusy ? Color.parseColor("#9CA3AF") : (isSelected ? Color.parseColor("#E6FFFFFF") : colMut()));
            cell.addView(tvSub);

            if (!isBusy) {
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (h == selectedToHour && !DataStore.isHourBusy(selectedCourtId, selectedDateIso, h, -1)) {
                            selectedToHour = Math.min(22, h + 1);
                        } else {
                            selectedFromHour = h;
                            selectedToHour = Math.min(22, h + 1);
                        }
                        renderScreen();
                    }
                });
            }
            slotGrid.addView(cell);
        }
        formCard.addView(slotGrid);

        // Hàng Từ / Đến
        LinearLayout rowTime = new LinearLayout(this);
        rowTime.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout colFrom = new LinearLayout(this);
        colFrom.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpFrom = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpFrom.rightMargin = dp(8);
        colFrom.setLayoutParams(lpFrom);
        colFrom.addView(createFieldLabel("Từ"));

        ArrayList<String> fromItems = new ArrayList<>();
        int fromSel = 0;
        for (int h = 6; h <= 21; h++) {
            if (h == selectedFromHour) fromSel = h - 6;
            fromItems.add(String.format(Locale.US, "%02d:00", h));
        }
        colFrom.addView(createStyledSpinner(fromItems, fromSel, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int nf = 6 + position;
                if (nf != selectedFromHour) {
                    selectedFromHour = nf;
                    if (selectedToHour <= selectedFromHour) selectedToHour = selectedFromHour + 1;
                    renderScreen();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        LinearLayout colTo = new LinearLayout(this);
        colTo.setOrientation(LinearLayout.VERTICAL);
        colTo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        colTo.addView(createFieldLabel("Đến"));

        ArrayList<String> toItems = new ArrayList<>();
        int toSel = 0;
        for (int h = selectedFromHour + 1; h <= 22; h++) {
            if (h == selectedToHour) toSel = toItems.size();
            toItems.add(String.format(Locale.US, "%02d:00", h));
        }
        colTo.addView(createStyledSpinner(toItems, toSel, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int nt = selectedFromHour + 1 + position;
                if (nt != selectedToHour) {
                    selectedToHour = nt;
                    renderScreen();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        rowTime.addView(colFrom);
        rowTime.addView(colTo);
        formCard.addView(rowTime);

        formCard.addView(createMintNote(String.format(Locale.US,
                "⏱ %02d:00 - %02d:00 = %d giờ%s",
                selectedFromHour, selectedToHour, q.hours,
                DataStore.pricingConfig.enabled ? " • giá theo khung giờ đang bật" : "")));

        // Công tắc Đặt cố định hàng tuần (-10%)
        LinearLayout recRow = new LinearLayout(this);
        recRow.setOrientation(LinearLayout.HORIZONTAL);
        recRow.setGravity(Gravity.CENTER_VERTICAL);
        recRow.setPadding(0, dp(8), 0, dp(4));

        TextView tvRecLbl = new TextView(this);
        tvRecLbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvRecLbl.setText("Đặt cố định hàng tuần (giảm thêm 10%)");
        tvRecLbl.setTextColor(colInk());
        tvRecLbl.setTextSize(13.2f);
        tvRecLbl.setTypeface(null, Typeface.BOLD);
        recRow.addView(tvRecLbl);

        Switch swRec = new Switch(this);
        swRec.setChecked(recurringBooking);
        swRec.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                recurringBooking = isChecked;
                renderScreen();
            }
        });
        recRow.addView(swRec);
        formCard.addView(recRow);

        if (recurringBooking) {
            final int[] wkChoices = {2, 4, 8, 12};
            ArrayList<String> wkLabels = new ArrayList<>();
            int wkIdx = 1;
            for (int i = 0; i < wkChoices.length; i++) {
                if (wkChoices[i] == recurringWeeks) wkIdx = i;
                wkLabels.add(wkChoices[i] + " tuần liên tiếp");
            }
            formCard.addView(createStyledSpinner(wkLabels, wkIdx, new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    if (wkChoices[position] != recurringWeeks) {
                        recurringWeeks = wkChoices[position];
                        renderScreen();
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {}
            }));
        }

        // Ô nhập Mã giảm giá + nút Áp dụng
        formCard.addView(createFieldLabel("Mã giảm giá"));
        LinearLayout vcRow = new LinearLayout(this);
        vcRow.setOrientation(LinearLayout.HORIZONTAL);
        vcRow.setGravity(Gravity.CENTER_VERTICAL);

        final EditText edtVc = createStyledEditText(voucherInputCode, "VD: DAVIES10 hoặc TRUA20");
        LinearLayout.LayoutParams vcLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vcLp.rightMargin = dp(8);
        edtVc.setLayoutParams(vcLp);
        vcRow.addView(edtVc);

        AppCompatButton btnApplyVc = createSmallButton("Áp dụng");
        btnApplyVc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                voucherInputCode = edtVc.getText().toString().trim().toUpperCase(Locale.US);
                renderScreen();
            }
        });
        vcRow.addView(btnApplyVc);
        formCard.addView(vcRow);

        if (!voucherInputCode.isEmpty()) {
            if (q.appliedVoucher != null) {
                formCard.addView(createMintNote("✅ " + q.appliedVoucher.desc + ": -" + formatMoney(q.voucherDiscount)));
            } else {
                TextView badVc = createMintNote("⚠️ Mã không hợp lệ, đang tắt hoặc ngoài khung giờ áp dụng");
                badVc.setTextColor(Color.parseColor("#DC2626"));
                formCard.addView(badVc);
            }
        }

        // Bảng chi tiết các khoản tính giá
        formCard.addView(createKeyValueRow("Tiền sân gốc", formatMoney(q.grossFee), false));
        if (q.vipDiscount > 0) {
            formCard.addView(createKeyValueRow("Ưu đãi hạng " + q.tier.name + " (-" + q.tier.discountPct + "%)",
                    "-" + formatMoney(q.vipDiscount), false));
        }
        if (q.voucherDiscount > 0 && q.appliedVoucher != null) {
            formCard.addView(createKeyValueRow("Mã " + q.appliedVoucher.code,
                    "-" + formatMoney(q.voucherDiscount), false));
        }
        if (q.recurringDiscount > 0) {
            formCard.addView(createKeyValueRow("Đặt cố định hàng tuần (-10%)",
                    "-" + formatMoney(q.recurringDiscount), false));
        }
        formCard.addView(createKeyValueRow("Tiền sân tạm tính" + (recurringBooking ? " / buổi" : ""),
                formatMoney(q.finalFee), false));

        int totalDep = 0;
        for (DataStore.PlanSession ps : okSessions) totalDep += ps.quote.deposit30;
        String depLabel = "Tiền cọc bắt buộc (30%)"
                + (recurringBooking && okSessions.size() > 1 ? " × " + okSessions.size() + " buổi" : "");
        formCard.addView(createKeyValueRow(depLabel, formatMoney(totalDep), true));

        if (!p0.available) {
            TextView tvBusyNote = createMintNote("⚠️ Khung giờ này đã có người đặt hoặc không hợp lệ.");
            tvBusyNote.setTextColor(Color.parseColor("#DC2626"));
            formCard.addView(tvBusyNote);

            AppCompatButton btnWait = createAmberButton("🔔 Đăng ký chờ khi có chỗ trống");
            btnWait.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    handleJoinWaitlist();
                }
            });
            formCard.addView(btnWait);
        } else {
            if (plan.size() > okSessions.size()) {
                formCard.addView(createMintNote("ℹ️ " + (plan.size() - okSessions.size()) + " tuần trùng giờ sẽ tự động được bỏ qua."));
            }
            final int finalDep = totalDep;
            AppCompatButton btnPay = createPrimaryButton("Đặt sân & Thanh toán cọc 30%");
            btnPay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showCustomerDepositVietQrModal(selCourt, plan, okSessions, finalDep);
                }
            });
            formCard.addView(btnPay);
        }

        containerDynamicBody.addView(formCard);
    }

    private void handleJoinWaitlist() {
        for (DataStore.DanhSachChoItem w : DataStore.listDanhSachCho) {
            if ("WAIT".equals(w.status) && w.courtId == selectedCourtId
                    && selectedDateIso.equals(w.dateIso)
                    && w.fromHour == selectedFromHour && w.toHour == selectedToHour) {
                UiPopupHelper.showWarning(this, "Đã đăng ký chờ", "Bạn đã có trong danh sách chờ của khung giờ này rồi.");
                return;
            }
        }
        DataStore.listDanhSachCho.add(new DataStore.DanhSachChoItem(
                DataStore.nextId(), selectedCourtId, selectedDateIso,
                selectedFromHour, selectedToHour, DataStore.currentCustomerPhone));
        UiPopupHelper.showRows(this, UiPopupHelper.TYPE_INFO, "Đã đăng ký danh sách chờ",
                new String[][]{
                        {"Sân", "Sân " + selectedCourtId},
                        {"Ngày chơi", DataStore.formatIsoToVN(selectedDateIso)},
                        {"Khung giờ", String.format(Locale.US, "%02d:00 - %02d:00", selectedFromHour, selectedToHour)},
                        {"Thông báo", "Tự động báo ngay khi có chỗ trống"}
                }, "Đã hiểu", new Runnable() {
                    @Override
                    public void run() {
                        customerListSubTab = 1;
                        switchTab(1);
                    }
                });
    }

    /**
     * Modal Quét VietQR thật 100% chuẩn EMVCo Napas247 để đặt cọc 30%
     */
    private void showCustomerDepositVietQrModal(final SanCauLong court,
                                                final ArrayList<DataStore.PlanSession> allPlan,
                                                final ArrayList<DataStore.PlanSession> okSessions,
                                                final int totalDeposit) {
        if (okSessions.isEmpty()) return;

        LinearLayout root = createModalRoot("Quét VietQR để cọc 30%");
        String memo = "COC SAN " + court.getId() + " " + DataStore.currentCustomerPhone;

        root.addView(buildRealVietQrCardView(totalDeposit, memo));

        LinearLayout infoBox = createSoftMintBox();
        infoBox.addView(createKeyValueRow("Ngân hàng nhận",
                DataStore.bankShortName + " • " + DataStore.bankAccountNo, false));
        infoBox.addView(createKeyValueRow("Chủ tài khoản", DataStore.bankAccountName, false));
        infoBox.addView(createKeyValueRow("Số tiền cọc", formatMoney(totalDeposit), true));
        infoBox.addView(createKeyValueRow("Nội dung CK", memo, false));
        String slotSummary = String.format(Locale.US, "%s • %02d:00-%02d:00%s",
                court.getTenSan(), selectedFromHour, selectedToHour,
                okSessions.size() > 1 ? " × " + okSessions.size() + " tuần" : "");
        infoBox.addView(createKeyValueRow("Sân / Khung giờ", slotSummary, false));
        root.addView(infoBox);

        if (allPlan.size() > okSessions.size()) {
            root.addView(createMintNote((allPlan.size() - okSessions.size()) + " tuần trùng giờ đã được bỏ qua."));
        }

        final AlertDialog dlg = createBottomModal(root);

        AppCompatButton btnConfirmPaid = createPrimaryButton("Tôi đã chuyển khoản cọc");
        btnConfirmPaid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                String seriesId = okSessions.size() > 1 ? ("S" + DataStore.nextId()) : null;
                for (int i = okSessions.size() - 1; i >= 0; i--) {
                    DataStore.PlanSession ps = okSessions.get(i);
                    final LichDatSan b = new LichDatSan(
                            DataStore.nextId(), court.getId(), court.getTenSan(),
                            DataStore.currentCustomerName, DataStore.currentCustomerPhone,
                            ps.dateIso, selectedFromHour, selectedToHour,
                            ps.quote.finalFee, ps.quote.deposit30, "CHO_DUYET", "Nguyễn Văn Hùng");
                    b.setMaChuoiCoDinh(seriesId);
                    DataStore.listLichDat.add(0, b);
                    if (ps.quote.appliedVoucher != null) {
                        ps.quote.appliedVoucher.usedCount++;
                    }
                    sqlHelper.createBookingAsync(
                            court.getId(), ps.dateIso, selectedFromHour, selectedToHour,
                            b.getKhungGio(), ps.quote.finalFee, ps.quote.deposit30,
                            "CHO_DUYET", false, DataStore.currentCustomerName,
                            DataStore.currentCustomerPhone, 0, seriesId != null ? seriesId : "",
                            new SqlServerHelper.BookingIdCallback() {
                                @Override
                                public void onCreated(int sqlBookingId) {
                                    b.setId(sqlBookingId);
                                }
                            });
                }

                notifyRoleWithPush("STAFF", "Đơn đặt sân mới",
                        court.getTenSan() + " • " + String.format(Locale.US, "%02d:00", selectedFromHour)
                                + (okSessions.size() > 1 ? " • chuỗi " + okSessions.size() + " buổi" : ""));
                DataStore.addAuditLog(sqlHelper, currentUserName, "Khách hàng",
                        "Gửi đơn đặt sân", court.getTenSan() + " • cọc " + formatMoney(totalDeposit));

                voucherInputCode = "";
                recurringBooking = false;
                customerListSubTab = 1;
                switchTab(1);

                UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_INFO,
                        okSessions.size() > 1 ? "Đã gửi đơn đặt cố định" : "Đã gửi đơn đặt sân",
                        new String[][]{
                                {"Trạng thái", "Chờ nhân viên xác nhận cọc"},
                                {"Số buổi", String.valueOf(okSessions.size())},
                                {"Tiền cọc 30%", formatMoney(totalDeposit)}
                        }, "Xem lịch của tôi", null);
            }
        });
        root.addView(btnConfirmPaid);

        AppCompatButton btnClose = createOutlineButton("Đóng");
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
     * Tab 1 Khách hàng: Lịch của tôi (3 mục con: Đang chơi | Sắp tới | Đã hoàn thành + Danh sách chờ)
     */
    private void renderCustomerListTab() {
        setHeaderContent("Lịch của tôi", "Theo dõi cọc, QR check-in và hóa đơn", null);

        containerDynamicBody.addView(createSegmentedBar(
                new String[]{"Đang chơi", "Sắp tới", "Đã hoàn thành"},
                customerListSubTab,
                new OnSegmentSelectListener() {
                    @Override
                    public void onSelect(int idx) {
                        customerListSubTab = idx;
                        renderScreen();
                    }
                }));

        ArrayList<LichDatSan> filtered = new ArrayList<>();
        for (LichDatSan b : DataStore.listLichDat) {
            if (!DataStore.belongsToCurrentCustomer(b)) continue;
            String st = b.getTrangThai();
            if (customerListSubTab == 0 && "DANG_CHOI".equals(st)) {
                filtered.add(b);
            } else if (customerListSubTab == 1 && ("CHO_DUYET".equals(st) || "DA_COC".equals(st))) {
                filtered.add(b);
            } else if (customerListSubTab == 2 && ("HOAN_THANH".equals(st) || "DA_HUY".equals(st) || "MAT_COC".equals(st))) {
                filtered.add(b);
            }
        }

        if (filtered.isEmpty()) {
            LinearLayout empty = createCard();
            TextView tv = new TextView(this);
            tv.setText("Chưa có đơn nào ở mục này.");
            tv.setTextColor(colMut());
            tv.setTextSize(13.8f);
            empty.addView(tv);
            containerDynamicBody.addView(empty);
        } else {
            for (final LichDatSan b : filtered) {
                containerDynamicBody.addView(buildCustomerBookingCard(b));
            }
        }

        // Hiển thị Danh sách chờ ở mục Sắp tới (Section 4.2)
        if (customerListSubTab == 1 && !DataStore.listDanhSachCho.isEmpty()) {
            containerDynamicBody.addView(createSectionHeading("Danh sách chờ"));
            for (final DataStore.DanhSachChoItem w : new ArrayList<>(DataStore.listDanhSachCho)) {
                LinearLayout wCard = createCard();
                LinearLayout top = createHorizontalRow();
                TextView tvName = new TextView(this);
                tvName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                tvName.setText("Sân " + w.courtId + " • " + DataStore.formatIsoToVN(w.dateIso));
                tvName.setTextColor(colInk());
                tvName.setTextSize(15f);
                tvName.setTypeface(null, Typeface.BOLD);
                top.addView(tvName);
                top.addView(createStatusPill(
                        "WAIT".equals(w.status) ? "Đang chờ" : "Đã có chỗ trống",
                        "WAIT".equals(w.status) ? "CHO_DUYET" : "DA_COC"));
                wCard.addView(top);

                TextView tvTime = new TextView(this);
                tvTime.setText(String.format(Locale.US, "%02d:00 - %02d:00", w.fromHour, w.toHour));
                tvTime.setTextColor(colMut());
                tvTime.setPadding(0, dp(4), 0, dp(6));
                wCard.addView(tvTime);

                LinearLayout actRow = new LinearLayout(this);
                actRow.setOrientation(LinearLayout.HORIZONTAL);
                if ("FREE".equals(w.status)) {
                    AppCompatButton btnBookNow = createPrimaryButton("Đặt ngay");
                    LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
                    lp1.rightMargin = dp(8);
                    btnBookNow.setLayoutParams(lp1);
                    btnBookNow.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedCourtId = w.courtId;
                            selectedDateIso = w.dateIso;
                            selectedFromHour = w.fromHour;
                            selectedToHour = w.toHour;
                            DataStore.listDanhSachCho.remove(w);
                            switchTab(0);
                        }
                    });
                    actRow.addView(btnBookNow);
                }

                AppCompatButton btnCancelWait = createOutlineButton("Hủy chờ");
                btnCancelWait.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
                btnCancelWait.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        DataStore.listDanhSachCho.remove(w);
                        renderScreen();
                    }
                });
                actRow.addView(btnCancelWait);
                wCard.addView(actRow);
                containerDynamicBody.addView(wCard);
            }
        }
    }

    private View buildCustomerBookingCard(final LichDatSan b) {
        LinearLayout card = createCard();

        LinearLayout top = createHorizontalRow();
        TextView tvTitle = new TextView(this);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvTitle.setText(b.getTenSan() + (b.isLaKhachVangLai() ? " • 🚶 Vãng lai" : ""));
        tvTitle.setTextColor(colInk());
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        top.addView(tvTitle);
        top.addView(createStatusPill(getBookingStatusLabel(b.getTrangThai()), b.getTrangThai()));
        card.addView(top);

        TextView tvSub = new TextView(this);
        tvSub.setText(b.getDisplayDateAndTime());
        tvSub.setTextColor(colMut());
        tvSub.setTextSize(13f);
        tvSub.setPadding(0, dp(4), 0, dp(6));
        card.addView(tvSub);

        String st = b.getTrangThai();
        if ("DANG_CHOI".equals(st)) {
            LinearLayout timerBox = createSoftMintBox();
            timerBox.setGravity(Gravity.CENTER);

            TextView tvTimer = new TextView(this);
            tvTimer.setTextColor(colBig());
            tvTimer.setTextSize(24f);
            tvTimer.setTypeface(null, Typeface.BOLD);
            registerTimerView(tvTimer, b.getStartTimeMillis());
            timerBox.addView(tvTimer);

            TextView tvSvc = new TextView(this);
            tvSvc.setText("Dịch vụ đã gọi: " + formatMoney(b.getTienDichVu()));
            tvSvc.setTextColor(colInk());
            tvSvc.setTextSize(13f);
            timerBox.addView(tvSvc);
            card.addView(timerBox);

            AppCompatButton btnDrink = createPrimaryButton("🥤 Gọi nước ngay");
            btnDrink.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    customerShopCourtId = b.getMaSan();
                    switchTab(2);
                }
            });
            card.addView(btnDrink);

            // Kiểm tra yêu cầu gia hạn đang chờ duyệt
            DataStore.YeuCauGiaHan waitingExt = null;
            for (DataStore.YeuCauGiaHan e : DataStore.listGiaHan) {
                if (e.bookingId == b.getId() && "WAIT".equals(e.status)) {
                    waitingExt = e;
                    break;
                }
            }
            if (waitingExt != null) {
                card.addView(createMintNote("⏳ Đã gửi yêu cầu gia hạn +" + waitingExt.extraMinutes + " phút (chờ quầy duyệt)"));
            } else {
                LinearLayout extRow = new LinearLayout(this);
                extRow.setOrientation(LinearLayout.HORIZONTAL);
                extRow.setPadding(0, dp(8), 0, 0);

                AppCompatButton btn30 = createOutlineButton("Chơi thêm 30 phút");
                LinearLayout.LayoutParams lp30 = new LinearLayout.LayoutParams(0, dp(42), 1f);
                lp30.rightMargin = dp(8);
                btn30.setLayoutParams(lp30);
                btn30.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        requestPlayExtension(b, 30);
                    }
                });

                AppCompatButton btn60 = createOutlineButton("Chơi thêm 1 giờ");
                btn60.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
                btn60.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        requestPlayExtension(b, 60);
                    }
                });

                extRow.addView(btn30);
                extRow.addView(btn60);
                card.addView(extRow);
            }
        } else {
            card.addView(createKeyValueRow("Tiền cọc 30%", formatMoney(b.getTienCoc30()), false));
            card.addView(createKeyValueRow("Còn lại trả tại sân",
                    formatMoney(Math.max(0, b.getTienSan() - b.getTienCoc30())), true));

            if ("CHO_DUYET".equals(st) || "DA_COC".equals(st)) {
                card.addView(createMintNote("Hủy trước ≥ 2 tiếng hoàn cọc, hủy muộn mất cọc 30%."));
                LinearLayout btnRow = new LinearLayout(this);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);
                btnRow.setPadding(0, dp(8), 0, 0);

                AppCompatButton btnQr = createOutlineButton("Xem QR cọc");
                LinearLayout.LayoutParams lq = new LinearLayout.LayoutParams(0, dp(42), 1f);
                lq.rightMargin = dp(8);
                btnQr.setLayoutParams(lq);
                btnQr.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showDepositQrPreviewModal(b);
                    }
                });

                AppCompatButton btnCancel = createOutlineButton("Hủy lịch");
                btnCancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
                btnCancel.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleCustomerCancelBooking(b);
                    }
                });
                btnRow.addView(btnQr);
                btnRow.addView(btnCancel);
                card.addView(btnRow);

                if ("DA_COC".equals(st)) {
                    AppCompatButton btnCheckinQr = createPrimaryButton("📱 Mã QR check-in");
                    btnCheckinQr.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showCustomerCheckinQrModal(b);
                        }
                    });
                    card.addView(btnCheckinQr);
                }
            } else if ("HOAN_THANH".equals(st)) {
                AppCompatButton btnReceipt = createOutlineButton("Xem hóa đơn chi tiết & Chia tiền nhóm");
                btnReceipt.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCustomerInvoiceAndSplitModal(b);
                    }
                });
                card.addView(btnReceipt);

                if (b.isDaDanhGia()) {
                    card.addView(createMintNote("✅ Bạn đã đánh giá hóa đơn này"));
                } else {
                    AppCompatButton btnRate = createAmberButton("⭐ Đánh giá nhân viên phục vụ");
                    btnRate.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showLucianStarRatingModal(b);
                        }
                    });
                    card.addView(btnRate);
                }
            }
        }
        return card;
    }

    private void requestPlayExtension(LichDatSan b, int minutes) {
        if (DataStore.isHourBusy(b.getMaSan(), b.getNgayIso(), b.getEndHourOccupied(), b.getId())) {
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_WARNING, "Chưa thể gia hạn",
                    new String[][]{{"Lý do", "Khung giờ kế tiếp đã có người đặt"}}, "Đã hiểu", null);
            return;
        }
        DataStore.listGiaHan.add(0, new DataStore.YeuCauGiaHan(DataStore.nextId(), b.getId(), b.getMaSan(), minutes));
        notifyRoleWithPush("STAFF", "Yêu cầu gia hạn", b.getTenSan() + " xin chơi thêm " + minutes + " phút");
        renderScreen();
        UiPopupHelper.showRows(this, UiPopupHelper.TYPE_SUCCESS, "Đã gửi yêu cầu gia hạn",
                new String[][]{
                        {"Sân", b.getTenSan()},
                        {"Thời gian thêm", "+" + minutes + " phút"},
                        {"Trạng thái", "Chờ nhân viên quầy duyệt"}
                }, "Đã hiểu", null);
    }

    private void handleCustomerCancelBooking(LichDatSan b) {
        String today = DataStore.getRealTodayIso();
        int nowH = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        boolean early = true;
        if (today.equals(b.getNgayIso())) {
            early = (b.getGioTu() - nowH) >= 2;
        } else if (b.getNgayIso().compareTo(today) < 0) {
            early = false;
        }

        if ("CHO_DUYET".equals(b.getTrangThai())) {
            b.setTrangThai("DA_HUY");
        } else {
            SanCauLong c = DataStore.findCourtById(b.getMaSan());
            if (c != null && "DA_DAT".equals(c.getTrangThai())) {
                c.setTrangThai("TRONG");
                sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "TRONG");
            }
            b.setTrangThai(early ? "DA_HUY" : "MAT_COC");
            if (early) {
                DataStore.doanhThuCocQR = Math.max(0, DataStore.doanhThuCocQR - b.getTienCoc30());
            }
        }

        sqlHelper.updateBookingStatusAsync(b.getId(), b.getTrangThai(), -1, -1, b.getMaSan(), b.getNgayIso(), b.getGioTu());
        DataStore.addAuditLog(sqlHelper, currentUserName, "Khách hàng", "Hủy lịch đặt",
                "Đơn #" + b.getId() + " • " + ("MAT_COC".equals(b.getTrangThai()) ? "mất cọc" : "hoàn cọc"));
        DataStore.checkWaitlistOnCancel(b.getMaSan(), b.getNgayIso());
        renderScreen();

        boolean lost = "MAT_COC".equals(b.getTrangThai());
        UiPopupHelper.showRows(this, lost ? UiPopupHelper.TYPE_WARNING : UiPopupHelper.TYPE_SUCCESS,
                lost ? "Hủy muộn – mất cọc 30%" : "Đã hủy lịch – hoàn cọc",
                new String[][]{
                        {"Sân", b.getTenSan()},
                        {"Tiền cọc", formatMoney(b.getTienCoc30())}
                }, "Đóng", null);
    }

    private void showDepositQrPreviewModal(LichDatSan b) {
        LinearLayout root = createModalRoot("QR cọc 30% – " + b.getTenSan());
        String memo = "COC SAN " + b.getMaSan() + " " + b.getSoDienThoai();
        root.addView(buildRealVietQrCardView(b.getTienCoc30(), memo));

        LinearLayout box = createSoftMintBox();
        box.addView(createKeyValueRow("Số tiền cọc", formatMoney(b.getTienCoc30()), true));
        box.addView(createKeyValueRow("Nội dung CK", memo, false));
        root.addView(box);

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnClose = createOutlineButton("Đóng");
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
     * Mã QR Check-in thật quét được (DA-CHK-<id>)
     */
    private void showCustomerCheckinQrModal(LichDatSan b) {
        LinearLayout root = createModalRoot("QR check-in – " + b.getTenSan());
        String code = "DA-CHK-" + b.getId();

        Bitmap qrBmp = VietQrGenerator.generateQrBitmapFromText(code, dp(200), Color.parseColor("#111827"));
        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(196), dp(196));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(6);
        iv.setLayoutParams(lp);
        iv.setImageBitmap(qrBmp);
        root.addView(iv);

        TextView tvCode = new TextView(this);
        tvCode.setGravity(Gravity.CENTER);
        tvCode.setText(code);
        tvCode.setTextColor(colBig());
        tvCode.setTextSize(18f);
        tvCode.setTypeface(null, Typeface.BOLD);
        root.addView(tvCode);

        root.addView(createMintNote("Đưa mã QR này cho nhân viên quét tại quầy để Check-in mở sân nhanh."));

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnClose = createOutlineButton("Đóng");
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
     * Modal Xem hóa đơn chi tiết + Chia tiền nhóm 2/3/4 người (mỗi người có VietQR thật riêng + Sao chép link)
     */
    private void showCustomerInvoiceAndSplitModal(final LichDatSan b) {
        LinearLayout root = createModalRoot(String.format(Locale.US, "Phiếu thu #HD%04d", b.getId()));
        final int counterPaid = Math.max(0, b.getTienSan() + b.getTienDichVu() - b.getTienCoc30());

        LinearLayout box = createSoftMintBox();
        box.addView(createKeyValueRow("Sân", b.getTenSan(), false));
        box.addView(createKeyValueRow("Ngày / giờ", b.getDisplayDateAndTime(), false));
        box.addView(createKeyValueRow("Tiền sân", formatMoney(b.getTienSan()), false));
        box.addView(createKeyValueRow("Dịch vụ", formatMoney(b.getTienDichVu()), false));
        if (!b.isLaKhachVangLai()) {
            box.addView(createKeyValueRow("Đã cọc 30%", "-" + formatMoney(b.getTienCoc30()), false));
        }
        box.addView(createKeyValueRow("Đã thu tại quầy", formatMoney(counterPaid), true));
        box.addView(createKeyValueRow("Thu ngân", b.getNhanVienThu(), false));
        root.addView(box);

        final AlertDialog dlg = createBottomModal(root);

        AppCompatButton btnSplit = createPrimaryButton("👥 Chia tiền nhóm (2 / 3 / 4 người)");
        btnSplit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showSplitBillModal(b, counterPaid);
            }
        });
        root.addView(btnSplit);

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showSplitBillModal(final LichDatSan b, final int totalToSplit) {
        LinearLayout root = createModalRoot("Chia tiền nhóm – " + b.getTenSan());
        root.addView(createMintNote("Số tiền cần chia tại quầy: " + formatMoney(totalToSplit)));

        final AlertDialog dlg = createBottomModal(root);

        int segIdx = (splitPeopleCount == 2) ? 0 : (splitPeopleCount == 3 ? 1 : 2);
        root.addView(createSegmentedBar(new String[]{"2 người", "3 người", "4 người"}, segIdx, new OnSegmentSelectListener() {
            @Override
            public void onSelect(int idx) {
                splitPeopleCount = new int[]{2, 3, 4}[idx];
                dlg.dismiss();
                showSplitBillModal(b, totalToSplit);
            }
        }));

        int n = splitPeopleCount;
        int per = (int) (Math.ceil(totalToSplit / (double) n / 1000.0) * 1000L);
        for (int i = 0; i < n; i++) {
            final int personNo = i + 1;
            final int shareAmount = (i < n - 1) ? per : Math.max(0, totalToSplit - per * (n - 1));

            LinearLayout pCard = createSoftMintBox();
            LinearLayout.LayoutParams pLp = (LinearLayout.LayoutParams) pCard.getLayoutParams();
            pLp.bottomMargin = dp(8);
            pCard.setLayoutParams(pLp);

            pCard.addView(createKeyValueRow("Người " + personNo, formatMoney(shareAmount), true));

            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);

            AppCompatButton btnQr = createSmallButton("QR riêng");
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(38), 1f);
            l1.rightMargin = dp(8);
            btnQr.setLayoutParams(l1);
            btnQr.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                    showSinglePersonSplitQrModal(b, totalToSplit, personNo, shareAmount);
                }
            });

            AppCompatButton btnCopy = createOutlineButton("Sao chép link");
            btnCopy.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
            btnCopy.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String link = String.format(Locale.US, "https://davies.arena/pay/HD%04d-%d", b.getId(), personNo);
                    ReportExportHelper.copyToClipboard(DaviesArenaActivity.this, "Link thanh toán", link);
                    UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                            "Đã sao chép link thanh toán",
                            new String[][]{{"Người " + personNo, formatMoney(shareAmount)}, {"Link", link}},
                            "Đã hiểu", null);
                }
            });

            actRow.addView(btnQr);
            actRow.addView(btnCopy);
            pCard.addView(actRow);
            root.addView(pCard);
        }

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showSinglePersonSplitQrModal(final LichDatSan b, final int totalToSplit, int personNo, int amount) {
        LinearLayout root = createModalRoot("QR VietQR – Người " + personNo);
        String memo = "CHIA HD" + b.getId() + " P" + personNo;
        root.addView(buildRealVietQrCardView(amount, memo));

        LinearLayout box = createSoftMintBox();
        box.addView(createKeyValueRow("Số tiền", formatMoney(amount), true));
        box.addView(createKeyValueRow("Nội dung CK", memo, false));
        root.addView(box);

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnBack = createOutlineButton("Quay lại bảng chia tiền");
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showSplitBillModal(b, totalToSplit);
            }
        });
        root.addView(btnBack);
        dlg.show();
    }

    /**
     * Modal Đánh giá sao Lucian #016 có hiệu ứng nhảy điểm 0.0 -> 5.0, nhãn cảm xúc & chip khen ngợi
     */
    private void showLucianStarRatingModal(final LichDatSan booking) {
        LinearLayout root = createModalRoot("Đánh giá nhân viên phục vụ");

        TextView tvStaff = new TextView(this);
        tvStaff.setGravity(Gravity.CENTER);
        tvStaff.setText("🧑‍💼\n" + booking.getNhanVienThu());
        tvStaff.setTextColor(colInk());
        tvStaff.setTextSize(16f);
        tvStaff.setTypeface(null, Typeface.BOLD);
        root.addView(tvStaff);

        TextView tvRole = new TextView(this);
        tvRole.setGravity(Gravity.CENTER);
        tvRole.setText("Thu ngân ca của bạn");
        tvRole.setTextColor(colMut());
        tvRole.setTextSize(12.5f);
        root.addView(tvRole);

        final int[] chosenStars = {5};
        final String[] starWords = {"Chạm vào sao", "Tệ", "Tạm được", "Tốt", "Rất tốt", "Tuyệt vời"};
        final String[] starColors = {"#6B7280", "#E5484D", "#F07A3E", "#E8A317", "#2FB37A", "#0D9488"};

        LinearLayout starsWrap = new LinearLayout(this);
        starsWrap.setOrientation(LinearLayout.HORIZONTAL);
        starsWrap.setGravity(Gravity.CENTER);
        starsWrap.setPadding(0, dp(12), 0, dp(4));

        final TextView tvBigScore = new TextView(this);
        tvBigScore.setText("5.0");
        tvBigScore.setTextSize(30f);
        tvBigScore.setTypeface(null, Typeface.BOLD);
        tvBigScore.setTextColor(Color.parseColor(starColors[5]));

        final TextView tvScoreWord = new TextView(this);
        tvScoreWord.setText("  Tuyệt vời");
        tvScoreWord.setTextSize(16f);
        tvScoreWord.setTypeface(null, Typeface.BOLD);
        tvScoreWord.setTextColor(Color.parseColor(starColors[5]));

        final TextView[] starViews = new TextView[5];
        for (int i = 0; i < 5; i++) {
            final int val = i + 1;
            final TextView sv = new TextView(this);
            sv.setText("★");
            sv.setTextSize(38f);
            sv.setPadding(dp(6), 0, dp(6), 0);
            sv.setTextColor(Color.parseColor("#FFAA2C"));
            sv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chosenStars[0] = val;
                    for (int k = 0; k < 5; k++) {
                        boolean on = (k < val);
                        starViews[k].setTextColor(on ? Color.parseColor("#FFAA2C") : Color.parseColor("#9CA3AF"));
                        starViews[k].setAlpha(on ? 1.0f : 0.35f);
                        if (on) {
                            starViews[k].setScaleX(1.25f);
                            starViews[k].setScaleY(1.25f);
                            starViews[k].animate().scaleX(1f).scaleY(1f).setDuration(200).start();
                        }
                    }
                    tvBigScore.setText(val + ".0");
                    tvBigScore.setTextColor(Color.parseColor(starColors[val]));
                    tvScoreWord.setText("  " + starWords[val]);
                    tvScoreWord.setTextColor(Color.parseColor(starColors[val]));
                }
            });
            starViews[i] = sv;
            starsWrap.addView(sv);
        }
        root.addView(starsWrap);

        LinearLayout scoreRow = new LinearLayout(this);
        scoreRow.setOrientation(LinearLayout.HORIZONTAL);
        scoreRow.setGravity(Gravity.CENTER);
        scoreRow.setPadding(0, 0, 0, dp(8));
        scoreRow.addView(tvBigScore);
        scoreRow.addView(tvScoreWord);
        root.addView(scoreRow);

        // Chip khen ngợi nhanh
        final String[] chipLabels = {"Phục vụ nhiệt tình", "Check-in nhanh", "Sân sạch đẹp", "Thái độ thân thiện"};
        final List<String> selectedChips = new ArrayList<>(Arrays.asList("Phục vụ nhiệt tình", "Sân sạch đẹp"));
        GridLayout chipGrid = new GridLayout(this);
        chipGrid.setColumnCount(2);
        for (final String cText : chipLabels) {
            final TextView chip = createSelectableChip(cText, selectedChips.contains(cText));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(3), dp(3), dp(3), dp(3));
            chip.setLayoutParams(glp);
            chip.setGravity(Gravity.CENTER);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedChips.contains(cText)) selectedChips.remove(cText);
                    else selectedChips.add(cText);
                    styleSelectableChip(chip, selectedChips.contains(cText));
                }
            });
            chipGrid.addView(chip);
        }
        root.addView(chipGrid);

        root.addView(createFieldLabel("Nhận xét chi tiết"));
        final EditText edtCmt = createStyledEditText("Phục vụ nhiệt tình, sân sạch đẹp!", "Chia sẻ trải nghiệm của bạn...");
        root.addView(edtCmt);

        final AlertDialog dlg = createBottomModal(root);

        AppCompatButton btnSend = createPrimaryButton("Gửi đánh giá");
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int st = chosenStars[0];
                String cmt = edtCmt.getText().toString().trim();
                booking.setDaDanhGia(true);
                int sIdx = 0;
                for (int i = 0; i < DataStore.listNhanVien.size(); i++) {
                    NhanVienUyTin nv = DataStore.listNhanVien.get(i);
                    if (nv.getHoTen().equalsIgnoreCase(booking.getNhanVienThu())) {
                        nv.themDanhGia(st, cmt);
                        sIdx = i;
                        break;
                    }
                }
                DataStore.listReview.add(0, new DataStore.ReviewItem(
                        sIdx, booking.getNhanVienThu(), DataStore.currentCustomerName,
                        st, cmt.isEmpty() ? "(Không có nhận xét)" : cmt,
                        selectedChips.toArray(new String[0])));

                if (st <= 2) {
                    notifyRoleWithPush("ADMIN", "Đánh giá thấp mới (" + st + "⭐)",
                            "Khách " + DataStore.currentCustomerName + " chấm " + st + " sao cho " + booking.getNhanVienThu());
                    DataStore.addAuditLog(sqlHelper, currentUserName, "Khách hàng", "Đánh giá thấp", st + " sao cho " + booking.getNhanVienThu());
                }

                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                        "Cảm ơn bạn đã đánh giá!",
                        new String[][]{
                                {"Nhân viên", booking.getNhanVienThu()},
                                {"Số sao", st + ".0 ⭐"}
                        }, "Hoàn tất", null);
            }
        });
        root.addView(btnSend);
        root.addView(createMintNote("Mỗi hóa đơn chỉ được đánh giá 1 lần duy nhất."));
        dlg.show();
    }

    /**
     * Tab 2 Khách hàng: Gọi nước & Phụ kiện giao tận sân (Section 4.7)
     */
    private void renderCustomerShopTab() {
        setHeaderContent("Gọi nước", "Đồ uống & phụ kiện giao tận sân", null);

        ArrayList<LichDatSan> playingCourts = new ArrayList<>();
        for (LichDatSan b : DataStore.listLichDat) {
            if ("DANG_CHOI".equals(b.getTrangThai()) && DataStore.belongsToCurrentCustomer(b)) {
                playingCourts.add(b);
            }
        }
        if (!playingCourts.isEmpty()) {
            boolean match = false;
            for (LichDatSan b : playingCourts) {
                if (b.getMaSan() == customerShopCourtId) match = true;
            }
            if (!match) customerShopCourtId = playingCourts.get(0).getMaSan();
        } else {
            customerShopCourtId = -1;
        }

        LinearLayout courtCard = createCard();
        courtCard.addView(createFieldLabel("Giao tới sân"));
        if (playingCourts.isEmpty()) {
            courtCard.addView(createMintNote("Bạn chưa có sân nào đang chơi. Hãy Check-in tại quầy để gọi nước tận sân."));
        } else {
            final ArrayList<LichDatSan> pList = playingCourts;
            ArrayList<String> names = new ArrayList<>();
            int selIdx = 0;
            for (int i = 0; i < pList.size(); i++) {
                if (pList.get(i).getMaSan() == customerShopCourtId) selIdx = i;
                names.add(pList.get(i).getTenSan() + " – đang chơi");
            }
            courtCard.addView(createStyledSpinner(names, selIdx, new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    customerShopCourtId = pList.get(position).getMaSan();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {}
            }));
        }
        containerDynamicBody.addView(courtCard);

        // Bộ lọc danh mục
        LinearLayout catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        catRow.setPadding(0, 0, 0, dp(10));
        final String[][] cats = {{"all", "Tất cả"}, {"drink", "Đồ uống"}, {"gear", "Phụ kiện cầu lông"}};
        for (final String[] c : cats) {
            TextView chip = createSelectableChip(c[1], c[0].equals(customerShopCat));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    customerShopCat = c[0];
                    renderScreen();
                }
            });
            catRow.addView(chip);
        }
        containerDynamicBody.addView(catRow);

        // Danh sách món
        for (final DichVuKho x : DataStore.listDichVu) {
            if (!"all".equals(customerShopCat) && !customerShopCat.equals(x.getDanhMuc())) continue;

            LinearLayout pCard = createCard();
            LinearLayout row = createHorizontalRow();

            row.addView(createProductThumbView(x, 56));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvN = new TextView(this);
            tvN.setText(x.getTenMon());
            tvN.setTextColor(colInk());
            tvN.setTextSize(14.5f);
            tvN.setTypeface(null, Typeface.BOLD);
            info.addView(tvN);

            TextView tvP = new TextView(this);
            tvP.setText(formatMoney(x.getDonGia()) + " • tồn " + x.getSoLuongTon());
            tvP.setTextColor(colMut());
            tvP.setTextSize(12f);
            info.addView(tvP);
            row.addView(info);

            final int curQty = customerCart.containsKey(x.getId()) ? customerCart.get(x.getId()) : 0;
            TextView btnMinus = createRoundCircleBtn("−");
            btnMinus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int nq = Math.max(0, curQty - 1);
                    if (nq == 0) customerCart.remove(x.getId());
                    else customerCart.put(x.getId(), nq);
                    renderScreen();
                }
            });

            TextView tvQ = new TextView(this);
            tvQ.setLayoutParams(new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
            tvQ.setGravity(Gravity.CENTER);
            tvQ.setText(String.valueOf(curQty));
            tvQ.setTextColor(colInk());
            tvQ.setTypeface(null, Typeface.BOLD);

            TextView btnPlus = createRoundCircleBtn("+");
            btnPlus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int nq = Math.min(x.getSoLuongTon(), curQty + 1);
                    customerCart.put(x.getId(), nq);
                    renderScreen();
                }
            });

            row.addView(btnMinus);
            row.addView(tvQ);
            row.addView(btnPlus);
            pCard.addView(row);
            containerDynamicBody.addView(pCard);
        }

        // Thẻ Ghi chú nhanh + Phương thức thanh toán
        LinearLayout noteCard = createCard();
        noteCard.addView(createFieldLabel("Ghi chú nhanh"));
        GridLayout nGrid = new GridLayout(this);
        nGrid.setColumnCount(2);
        for (final String qn : new String[]{"Nhiều đá", "Ướp lạnh", "Giao gấp", "Kiểm tra vợt"}) {
            final TextView ch = createSelectableChip(qn, customerQuickNotes.contains(qn));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(3), dp(3), dp(3), dp(3));
            ch.setLayoutParams(glp);
            ch.setGravity(Gravity.CENTER);
            ch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (customerQuickNotes.contains(qn)) customerQuickNotes.remove(qn);
                    else customerQuickNotes.add(qn);
                    styleSelectableChip(ch, customerQuickNotes.contains(qn));
                }
            });
            nGrid.addView(ch);
        }
        noteCard.addView(nGrid);

        final EditText edtCustom = createStyledEditText(customerCustomNote, "Ghi chú tùy chọn...");
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dp(8);
        edtCustom.setLayoutParams(cLp);
        noteCard.addView(edtCustom);

        noteCard.addView(createFieldLabel("Phương thức thanh toán"));
        noteCard.addView(createSegmentedBar(new String[]{"Cộng vào bill", "VietQR ngay"},
                "BILL".equals(customerPayMode) ? 0 : 1,
                new OnSegmentSelectListener() {
                    @Override
                    public void onSelect(int idx) {
                        customerCustomNote = edtCustom.getText().toString();
                        customerPayMode = (idx == 0) ? "BILL" : "QR";
                        renderScreen();
                    }
                }));
        containerDynamicBody.addView(noteCard);

        // Thanh tổng giỏ hàng (.cartbar)
        int totalItems = 0;
        int totalVnd = 0;
        for (Map.Entry<Integer, Integer> e : customerCart.entrySet()) {
            DichVuKho dv = DataStore.findServiceById(e.getKey());
            if (dv != null && e.getValue() > 0) {
                totalItems += e.getValue();
                totalVnd += e.getValue() * dv.getDonGia();
            }
        }

        LinearLayout cartBar = createCard();
        GradientDrawable cbBg = new GradientDrawable();
        cbBg.setColor(colCard());
        cbBg.setCornerRadius(dp(22));
        cbBg.setStroke(dp(2), Color.parseColor("#10B981"));
        cartBar.setBackground(cbBg);

        LinearLayout cbRow = createHorizontalRow();
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvCnt = new TextView(this);
        tvCnt.setText(totalItems + " món đã chọn");
        tvCnt.setTextColor(colMut());
        tvCnt.setTextSize(12f);
        left.addView(tvCnt);

        TextView tvSum = new TextView(this);
        tvSum.setText(formatMoney(totalVnd));
        tvSum.setTextColor(colBig());
        tvSum.setTextSize(21f);
        tvSum.setTypeface(null, Typeface.BOLD);
        left.addView(tvSum);
        cbRow.addView(left);

        final int finalTotal = totalVnd;
        AppCompatButton btnSendOrd = createSmallButton("Gửi đơn gọi nước");
        btnSendOrd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                customerCustomNote = edtCustom.getText().toString().trim();
                handleSendCustomerDrinkOrder(finalTotal);
            }
        });
        cbRow.addView(btnSendOrd);
        cartBar.addView(cbRow);
        containerDynamicBody.addView(cartBar);
    }

    private void handleSendCustomerDrinkOrder(final int totalVnd) {
        if (customerShopCourtId <= 0) {
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_WARNING, "Chưa có sân đang chơi",
                    new String[][]{{"Gợi ý", "Hãy check-in mở sân tại quầy trước khi gọi nước"}}, "Đã hiểu", null);
            return;
        }
        if (totalVnd <= 0) {
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_WARNING, "Giỏ hàng đang trống",
                    new String[][]{{"Gợi ý", "Vui lòng chọn ít nhất 1 món đồ uống hoặc phụ kiện"}}, "Đã hiểu", null);
            return;
        }
        if ("QR".equals(customerPayMode)) {
            LinearLayout root = createModalRoot("Thanh toán VietQR gọi nước");
            String memo = "NUOC SAN " + customerShopCourtId + " " + DataStore.currentCustomerPhone;
            root.addView(buildRealVietQrCardView(totalVnd, memo));

            LinearLayout box = createSoftMintBox();
            box.addView(createKeyValueRow("Số tiền", formatMoney(totalVnd), true));
            box.addView(createKeyValueRow("Nội dung CK", memo, false));
            root.addView(box);

            final AlertDialog dlg = createBottomModal(root);
            AppCompatButton btnPaid = createPrimaryButton("Tôi đã chuyển khoản");
            btnPaid.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                    finalizeCustomerDrinkOrder(totalVnd);
                }
            });
            root.addView(btnPaid);

            AppCompatButton btnClose = createOutlineButton("Đóng");
            btnClose.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });
            root.addView(btnClose);
            dlg.show();
        } else {
            finalizeCustomerDrinkOrder(totalVnd);
        }
    }

    private void finalizeCustomerDrinkOrder(int totalVnd) {
        StringBuilder noteSb = new StringBuilder();
        for (String qn : customerQuickNotes) {
            if (noteSb.length() > 0) noteSb.append(" • ");
            noteSb.append(qn);
        }
        if (!customerCustomNote.isEmpty()) {
            if (noteSb.length() > 0) noteSb.append(" • ");
            noteSb.append(customerCustomNote);
        }

        DataStore.DonGoiDichVu ord = new DataStore.DonGoiDichVu(
                DataStore.nextId(), customerShopCourtId, "Sân " + customerShopCourtId,
                customerCart, totalVnd, noteSb.toString(), customerPayMode, "WAIT");
        DataStore.listDonDichVu.add(0, ord);
        notifyRoleWithPush("STAFF", "Đơn gọi nước mới", "Sân " + customerShopCourtId + " • " + formatMoney(totalVnd));

        customerCart.clear();
        customerQuickNotes.clear();
        customerCustomNote = "";
        renderScreen();

        UiPopupHelper.showRows(this, UiPopupHelper.TYPE_SUCCESS, "Đã gửi đơn gọi nước",
                new String[][]{
                        {"Giao tới", ord.tenSan},
                        {"Tổng tiền", formatMoney(ord.tongTien)},
                        {"Thanh toán", "QR".equals(ord.payMethod) ? "VietQR (đã trả)" : "Cộng vào bill cuối giờ"}
                }, "Xong", null);
    }

    /**
     * Tab 3 Khách hàng: Tài khoản, Hạng VIP, Lịch tuần, Lịch sử HĐ, Hộp thư, Chat với quầy, Mã giảm giá
     */
    private void renderCustomerAccountTab() {
        setHeaderContent("Tài khoản", "Thành viên Davies Arena", null);

        LinearLayout profCard = createCard();
        profCard.setGravity(Gravity.CENTER_HORIZONTAL);

        // Avatar tròn gradient (.av)
        TextView tvAv = new TextView(this);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        avLp.bottomMargin = dp(8);
        tvAv.setLayoutParams(avLp);
        tvAv.setGravity(Gravity.CENTER);
        tvAv.setBackgroundResource(R.drawable.bg_nav_bubble_emerald);
        tvAv.setText(DataStore.currentCustomerName.substring(0, 1).toUpperCase(Locale.US));
        tvAv.setTextColor(Color.WHITE);
        tvAv.setTextSize(26f);
        tvAv.setTypeface(null, Typeface.BOLD);
        profCard.addView(tvAv);

        TextView tvName = new TextView(this);
        tvName.setText(DataStore.currentCustomerName);
        tvName.setTextColor(colInk());
        tvName.setTextSize(18f);
        tvName.setTypeface(null, Typeface.BOLD);
        profCard.addView(tvName);

        TextView tvPhone = new TextView(this);
        tvPhone.setText(DataStore.currentCustomerPhone + " • Mã KH: " + DataStore.currentCustomerCode);
        tvPhone.setTextColor(colMut());
        tvPhone.setTextSize(12.8f);
        tvPhone.setPadding(0, dp(2), 0, dp(8));
        profCard.addView(tvPhone);

        // Khung Hạng VIP & Thanh tiến độ
        DataStore.VipTier tier = DataStore.getVipTierForPoints(DataStore.customerVipPoints);
        DataStore.VipTier nextTier = DataStore.getNextVipTier(DataStore.customerVipPoints);
        LinearLayout vipBox = createSoftMintBox();
        TextView tvVip = new TextView(this);
        tvVip.setText("👑 Hạng " + tier.name + " • " + DataStore.customerVipPoints + " điểm • giảm " + tier.discountPct + "% tiền sân");
        tvVip.setTextColor(colBig());
        tvVip.setTextSize(13f);
        tvVip.setTypeface(null, Typeface.BOLD);
        vipBox.addView(tvVip);

        if (nextTier != null) {
            int span = Math.max(1, nextTier.minPoints - tier.minPoints);
            int pct = Math.min(100, Math.max(0, (DataStore.customerVipPoints - tier.minPoints) * 100 / span));
            vipBox.addView(createProgressBarView(pct));
            TextView tvNext = new TextView(this);
            tvNext.setText("Còn " + (nextTier.minPoints - DataStore.customerVipPoints) + " điểm để lên hạng " + nextTier.name);
            tvNext.setTextColor(colMut());
            tvNext.setTextSize(11.5f);
            vipBox.addView(tvNext);
        }
        profCard.addView(vipBox);

        int myTotalBookings = 0;
        for (LichDatSan b : DataStore.listLichDat) {
            if (DataStore.belongsToCurrentCustomer(b)) myTotalBookings++;
        }
        profCard.addView(createKeyValueRow("Tổng đơn đã đặt", String.valueOf(myTotalBookings), false));

        AppCompatButton btnEdit = createOutlineButton("Chỉnh sửa thông tin");
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditProfileModal();
            }
        });
        profCard.addView(btnEdit);
        containerDynamicBody.addView(profCard);

        // 5 mục truy cập nhanh (Section 4.10 & 4.11)
        int unreadChat = DataStore.countUnreadChatFor("CUSTOMER");
        String[][] menuItems = {
                {"📅", "Lịch chơi theo tuần", "WEEK"},
                {"🧾", "Lịch sử hóa đơn theo tháng", "HIST"},
                {"📬", "Hộp thư thông báo", "INBOX"},
                {"💬", "Chat với quầy lễ tân" + (unreadChat > 0 ? " (" + unreadChat + " mới)" : ""), "CHAT"},
                {"🎟️", "Mã giảm giá của tôi", "VC"}
        };
        for (final String[] item : menuItems) {
            LinearLayout mCard = createCard();
            LinearLayout row = createHorizontalRow();
            TextView tv = new TextView(this);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tv.setText(item[0] + "  " + item[1]);
            tv.setTextColor(colInk());
            tv.setTextSize(14.5f);
            tv.setTypeface(null, Typeface.BOLD);

            TextView arrow = new TextView(this);
            arrow.setText("›");
            arrow.setTextColor(colMut());
            arrow.setTextSize(20f);
            row.addView(tv);
            row.addView(arrow);
            mCard.addView(row);

            mCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switch (item[2]) {
                        case "WEEK": showCustomerWeekScheduleModal(); break;
                        case "HIST": showCustomerMonthlyHistoryModal(); break;
                        case "INBOX": showRoleInboxModal("CUSTOMER", "Hộp thư thông báo"); break;
                        case "CHAT": showTwoWayChatModal("CUSTOMER"); break;
                        case "VC": showCustomerVouchersModal(); break;
                    }
                }
            });
            containerDynamicBody.addView(mCard);
        }
    }

    private void showEditProfileModal() {
        LinearLayout root = createModalRoot("Chỉnh sửa thông tin");
        root.addView(createFieldLabel("Họ tên"));
        final EditText edtN = createStyledEditText(DataStore.currentCustomerName, "Nhập họ tên");
        root.addView(edtN);
        root.addView(createFieldLabel("Số điện thoại"));
        final EditText edtP = createStyledEditText(DataStore.currentCustomerPhone, "Nhập số điện thoại");
        edtP.setInputType(InputType.TYPE_CLASS_PHONE);
        root.addView(edtP);

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnSave = createPrimaryButton("Lưu thay đổi");
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String nn = edtN.getText().toString().trim();
                String np = edtP.getText().toString().trim();
                if (!nn.isEmpty()) {
                    DataStore.currentCustomerName = nn;
                    currentUserName = nn;
                }
                if (!np.isEmpty()) DataStore.currentCustomerPhone = np;
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                        "Đã cập nhật hồ sơ", new String[][]{{"Họ tên", DataStore.currentCustomerName}, {"SĐT", DataStore.currentCustomerPhone}}, "Xong", null);
            }
        });
        root.addView(btnSave);

        AppCompatButton btnClose = createOutlineButton("Hủy");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showCustomerWeekScheduleModal() {
        LinearLayout root = createModalRoot("Lịch chơi theo tuần");
        final AlertDialog dlg = createBottomModal(root);

        LinearLayout wkRow = new LinearLayout(this);
        wkRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 7; i++) {
            final int dIdx = i;
            boolean on = (i == customerWeekModalDayIdx);
            TextView b = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            if (i < 6) lp.rightMargin = dp(4);
            b.setLayoutParams(lp);
            b.setGravity(Gravity.CENTER);
            b.setText(DataStore.DAYS_SHORT[i]);
            b.setTextSize(12f);
            b.setTypeface(null, Typeface.BOLD);
            b.setTextColor(on ? Color.WHITE : colInk());
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12));
            bg.setColor(on ? Color.parseColor("#10B981") : colInputBg());
            bg.setStroke(dp(1), on ? Color.parseColor("#10B981") : colBorder());
            b.setBackground(bg);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    customerWeekModalDayIdx = dIdx;
                    dlg.dismiss();
                    showCustomerWeekScheduleModal();
                }
            });
            wkRow.addView(b);
        }
        root.addView(wkRow);

        int count = 0;
        for (LichDatSan b : DataStore.listLichDat) {
            if (!DataStore.belongsToCurrentCustomer(b)) continue;
            if ("DA_HUY".equals(b.getTrangThai())) continue;
            if (DataStore.getMondayDayIndex(b.getNgayIso()) == customerWeekModalDayIdx) {
                count++;
                LinearLayout item = createSoftMintBox();
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) item.getLayoutParams();
                lp.topMargin = dp(8);
                item.setLayoutParams(lp);
                item.addView(createKeyValueRow(b.getTenSan() + " (" + b.getNgayIso() + ")",
                        String.format(Locale.US, "%02d:00 - %02d:00", b.getGioTu(), b.getGioDen()), false));
                root.addView(item);
            }
        }
        if (count == 0) {
            root.addView(createMintNote("Không có lịch đặt sân trong thứ này."));
        }

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showCustomerMonthlyHistoryModal() {
        LinearLayout root = createModalRoot("Lịch sử hóa đơn theo tháng");
        final AlertDialog dlg = createBottomModal(root);

        int shown = 0;
        for (final LichDatSan b : DataStore.listLichDat) {
            if (DataStore.belongsToCurrentCustomer(b) && "HOAN_THANH".equals(b.getTrangThai())) {
                shown++;
                LinearLayout rowBox = createSoftMintBox();
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) rowBox.getLayoutParams();
                lp.topMargin = dp(8);
                rowBox.setLayoutParams(lp);
                rowBox.addView(createKeyValueRow(b.getTenSan() + " • " + b.getNgayIso(),
                        formatMoney(b.getTienSan() + b.getTienDichVu()), true));
                rowBox.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        showCustomerInvoiceAndSplitModal(b);
                    }
                });
                root.addView(rowBox);
            }
        }
        if (shown == 0) {
            root.addView(createMintNote("Chưa có hóa đơn hoàn thành."));
        }

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showCustomerVouchersModal() {
        LinearLayout root = createModalRoot("Mã giảm giá của tôi");
        final AlertDialog dlg = createBottomModal(root);

        int count = 0;
        for (final DataStore.VoucherItem v : DataStore.listVouchers) {
            if (!v.active) continue;
            count++;
            LinearLayout vBox = createSoftMintBox();
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) vBox.getLayoutParams();
            lp.topMargin = dp(8);
            vBox.setLayoutParams(lp);

            LinearLayout top = createHorizontalRow();
            TextView tvCode = new TextView(this);
            tvCode.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvCode.setText("🎟️ " + v.code);
            tvCode.setTextColor(colBig());
            tvCode.setTextSize(15f);
            tvCode.setTypeface(null, Typeface.BOLD);
            top.addView(tvCode);

            AppCompatButton btnUse = createSmallButton("Dùng mã");
            btnUse.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    voucherInputCode = v.code;
                    dlg.dismiss();
                    switchTab(0);
                }
            });
            top.addView(btnUse);
            vBox.addView(top);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(v.desc);
            tvDesc.setTextColor(colMut());
            tvDesc.setTextSize(12.5f);
            vBox.addView(tvDesc);
            root.addView(vBox);
        }
        if (count == 0) root.addView(createMintNote("Hiện chưa có mã giảm giá nào đang mở."));

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    // ==================== HỘP THƯ THÔNG BÁO & CHAT HAI CHIỀU (KHÁCH ↔ QUẦY) ====================

    public void showRoleInboxModal(String role, String modalTitle) {
        LinearLayout root = createModalRoot(modalTitle);
        int count = 0;
        for (DataStore.RoleNotification n : DataStore.listRoleNotes) {
            if (role.equalsIgnoreCase(n.targetRole)) {
                n.read = true;
                count++;
                LinearLayout box = createSoftMintBox();
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) box.getLayoutParams();
                lp.topMargin = dp(8);
                box.setLayoutParams(lp);

                TextView tvT = new TextView(this);
                tvT.setText("🔔 " + n.title + " • " + n.timeStr);
                tvT.setTextColor(colInk());
                tvT.setTextSize(13.5f);
                tvT.setTypeface(null, Typeface.BOLD);
                box.addView(tvT);

                TextView tvM = new TextView(this);
                tvM.setText(n.message);
                tvM.setTextColor(colMut());
                tvM.setTextSize(12.8f);
                box.addView(tvM);
                root.addView(box);
            }
        }
        if (count == 0) root.addView(createMintNote("Chưa có thông báo nào."));
        updateHeaderBellBadge();

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                renderScreen();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    public void showTwoWayChatModal(final String myRole) {
        for (DataStore.ChatMessage m : DataStore.listChatMessages) {
            if (!m.senderRole.equalsIgnoreCase(myRole)) m.readByOther = true;
        }
        updateHeaderBellBadge();

        LinearLayout root = createModalRoot("CUSTOMER".equals(myRole) ? "💬 Chat với quầy lễ tân" : "💬 Chat hỗ trợ khách hàng");
        final AlertDialog dlg = createBottomModal(root);

        for (DataStore.ChatMessage m : DataStore.listChatMessages) {
            boolean isMine = m.senderRole.equalsIgnoreCase(myRole);
            LinearLayout msgBubble = new LinearLayout(this);
            msgBubble.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.gravity = isMine ? Gravity.END : Gravity.START;
            blp.topMargin = dp(6);
            msgBubble.setLayoutParams(blp);
            msgBubble.setPadding(dp(12), dp(8), dp(12), dp(8));

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(isMine ? Color.parseColor("#10B981") : colMintBg());
            msgBubble.setBackground(bg);

            TextView tvWho = new TextView(this);
            tvWho.setText(m.senderName + " • " + m.timeStr);
            tvWho.setTextSize(10.5f);
            tvWho.setTextColor(isMine ? Color.parseColor("#E6FFFFFF") : colMut());
            msgBubble.addView(tvWho);

            TextView tvTxt = new TextView(this);
            tvTxt.setText(m.content);
            tvTxt.setTextSize(13.5f);
            tvTxt.setTextColor(isMine ? Color.WHITE : colInk());
            msgBubble.addView(tvTxt);
            root.addView(msgBubble);
        }

        // Chip gợi ý nhanh cho Khách hàng (Section 4.11)
        final EditText edtMsg = createStyledEditText("", "Nhập tin nhắn...");
        if ("CUSTOMER".equals(myRole)) {
            LinearLayout sugRow = new LinearLayout(this);
            sugRow.setOrientation(LinearLayout.HORIZONTAL);
            sugRow.setPadding(0, dp(8), 0, dp(4));
            for (final String sug : new String[]{"Đổi giờ đặt", "Quên đồ ở sân", "Hỏi giá sân"}) {
                TextView ch = createSelectableChip(sug, false);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = dp(6);
                ch.setLayoutParams(clp);
                ch.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        edtMsg.setText(sug);
                    }
                });
                sugRow.addView(ch);
            }
            root.addView(sugRow);
        }

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.setPadding(0, dp(8), 0, 0);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        elp.rightMargin = dp(8);
        edtMsg.setLayoutParams(elp);
        inputRow.addView(edtMsg);

        AppCompatButton btnSend = createSmallButton("Gửi");
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = edtMsg.getText().toString().trim();
                if (txt.isEmpty()) return;
                String senderName = "CUSTOMER".equals(myRole)
                        ? DataStore.currentCustomerName
                        : DataStore.listNhanVien.get(currentStaffIdx).getHoTen();
                DataStore.listChatMessages.add(new DataStore.ChatMessage(myRole, senderName, txt, DataStore.nowHHmm(), false));
                String otherRole = "CUSTOMER".equals(myRole) ? "STAFF" : "CUSTOMER";
                notifyRoleWithPush(otherRole, "Tin nhắn mới từ " + senderName, txt);
                dlg.dismiss();
                showTwoWayChatModal(myRole);
            }
        });
        inputRow.addView(btnSend);
        root.addView(inputRow);

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                renderScreen();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    // ==================== ROLE 2: NHÂN VIÊN TRỰC QUẦY (4 TABS + KHÁCH VÃNG LAI) ====================

    /**
     * Tab 0 Nhân viên: Sơ đồ sân + Quét QR + Khách vãng lai (Section 5.2, 5.3, 5.4 & Section 12)
     */
    private void renderStaffMapTab() {
        setHeaderContent("Sơ đồ sân", "Cập nhật thời gian thực", null);

        // Cụm 3 nút tác vụ nhanh đầu trang: Quét QR check-in | Khách vãng lai | Chat khách
        LinearLayout topBtns = new LinearLayout(this);
        topBtns.setOrientation(LinearLayout.HORIZONTAL);
        topBtns.setPadding(0, 0, 0, dp(10));

        AppCompatButton btnScan = createSmallButton("📷 Quét QR");
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp1.rightMargin = dp(6);
        btnScan.setLayoutParams(lp1);
        btnScan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffScanCheckinQrModal();
            }
        });

        AppCompatButton btnWalkin = createAmberButton("🚶 Vãng lai");
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp2.rightMargin = dp(6);
        btnWalkin.setLayoutParams(lp2);
        btnWalkin.setTextSize(12f);
        btnWalkin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWalkInCourtPickerModal();
            }
        });

        int unreadChat = DataStore.countUnreadChatFor("STAFF");
        AppCompatButton btnChat = createOutlineButton("💬 Chat" + (unreadChat > 0 ? " (" + unreadChat + ")" : ""));
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        btnChat.setLayoutParams(lp3);
        btnChat.setTextSize(12f);
        btnChat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTwoWayChatModal("STAFF");
            }
        });

        topBtns.addView(btnScan);
        topBtns.addView(btnWalkin);
        topBtns.addView(btnChat);
        containerDynamicBody.addView(topBtns);

        // Thẻ 4 ô màu thống kê
        int cFree = 0, cBooked = 0, cPlaying = 0, cMaint = 0;
        for (SanCauLong s : DataStore.listSan) {
            if ("TRONG".equals(s.getTrangThai())) cFree++;
            else if ("DA_DAT".equals(s.getTrangThai())) cBooked++;
            else if ("DANG_CHOI".equals(s.getTrangThai())) cPlaying++;
            else cMaint++;
        }

        LinearLayout statCard = createCard();
        LinearLayout statRow = new LinearLayout(this);
        statRow.setOrientation(LinearLayout.HORIZONTAL);
        statRow.addView(createColoredStatBox(String.valueOf(cFree), "Trống", R.drawable.bg_court_free, true));
        statRow.addView(createColoredStatBox(String.valueOf(cBooked), "Đã cọc", R.drawable.bg_court_booked, true));
        statRow.addView(createColoredStatBox(String.valueOf(cPlaying), "Đang chơi", R.drawable.bg_court_playing, true));
        statRow.addView(createColoredStatBox(String.valueOf(cMaint), "Bảo trì", R.drawable.bg_court_maint, false));
        statCard.addView(statRow);
        containerDynamicBody.addView(statCard);

        containerDynamicBody.addView(buildCourtGridView(false));
    }

    private void showStaffScanCheckinQrModal() {
        LinearLayout root = createModalRoot("Quét QR check-in tại quầy");
        root.addView(createMintNote("Chọn nhanh mã QR của khách đã cọc bên dưới hoặc nhập mã DA-CHK-<số đơn>."));

        final AlertDialog dlg = createBottomModal(root);

        int count = 0;
        for (final LichDatSan b : DataStore.listLichDat) {
            if ("DA_COC".equals(b.getTrangThai())) {
                count++;
                final String code = "DA-CHK-" + b.getId();
                AppCompatButton btn = createOutlineButton(String.format(Locale.US,
                        "📷 %s • %s • %02d:00", code, b.getTenSan(), b.getGioTu()));
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        performQrCodeCheckIn(code);
                    }
                });
                root.addView(btn);
            }
        }
        if (count == 0) root.addView(createMintNote("Hiện chưa có đơn nào ở trạng thái Đã cọc 30%."));

        root.addView(createFieldLabel("Hoặc nhập mã QR thủ công"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final EditText edtCode = createStyledEditText("", "VD: DA-CHK-1");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(8);
        edtCode.setLayoutParams(lp);
        row.addView(edtCode);

        AppCompatButton btnOk = createSmallButton("Xác nhận");
        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                performQrCodeCheckIn(edtCode.getText().toString().trim());
            }
        });
        row.addView(btnOk);
        root.addView(row);

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void performQrCodeCheckIn(String rawCode) {
        String clean = rawCode.toUpperCase(Locale.US).trim();
        if (!clean.startsWith("DA-CHK-")) {
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_ERROR, "Mã QR không hợp lệ",
                    new String[][]{{"Mã đã quét", rawCode.isEmpty() ? "(trống)" : rawCode}, {"Gợi ý", "Định dạng đúng: DA-CHK-<mã đơn>"}},
                    "Thử lại", null);
            return;
        }
        try {
            int id = Integer.parseInt(clean.substring("DA-CHK-".length()).trim());
            LichDatSan b = DataStore.findBookingById(id);
            if (b == null || !"DA_COC".equals(b.getTrangThai())) {
                UiPopupHelper.showRows(this, UiPopupHelper.TYPE_ERROR, "Không thể Check-in",
                        new String[][]{{"Mã", clean}, {"Lý do", "Đơn không tồn tại hoặc chưa xác nhận cọc 30%"}},
                        "Kiểm tra lại", null);
                return;
            }
            executeCourtCheckIn(b);
        } catch (Exception e) {
            UiPopupHelper.showError(this, "Mã không hợp lệ", "Không đọc được số đơn từ mã " + rawCode);
        }
    }

    private void executeCourtCheckIn(LichDatSan b) {
        SanCauLong c = DataStore.findCourtById(b.getMaSan());
        if (c == null) return;
        if ("DANG_CHOI".equals(c.getTrangThai()) || "BAO_TRI".equals(c.getTrangThai())) {
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_WARNING, "Chưa thể mở sân",
                    new String[][]{{"Sân", c.getTenSan()}, {"Lý do", "BAO_TRI".equals(c.getTrangThai()) ? "Sân đang bảo trì" : "Sân đang có khách chơi"}},
                    "Đã hiểu", null);
            return;
        }
        b.setTrangThai("DANG_CHOI");
        b.setStartTimeMillis(System.currentTimeMillis());
        c.setTrangThai("DANG_CHOI");
        sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "DANG_CHOI");
        sqlHelper.updateBookingStatusAsync(b.getId(), "DANG_CHOI", -1, -1, b.getMaSan(), b.getNgayIso(), b.getGioTu());

        notifyRoleWithPush("CUSTOMER", "Bắt đầu tính giờ chơi", c.getTenSan() + " đã được mở tại quầy.");
        DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Check-in mở sân",
                c.getTenSan() + " • Đơn #" + b.getId());
        renderScreen();

        UiPopupHelper.showRows(this, UiPopupHelper.TYPE_SUCCESS, "Check-in thành công!",
                new String[][]{
                        {"Sân", c.getTenSan()},
                        {"Khách hàng", b.getTenKhach()},
                        {"Khung giờ", String.format(Locale.US, "%02d:00 - %02d:00", b.getGioTu(), b.getGioDen())}
                }, "Xong", null);
    }

    /**
     * Luồng Khách vãng lai (Section 12.1 - 12.6): Mở sân trực tiếp không cần đặt trước, không cọc 30%
     */
    private void showWalkInCourtPickerModal() {
        LinearLayout root = createModalRoot("🚶 Khách vãng lai (Chơi ngay)");
        root.addView(createMintNote("Chọn sân đang TRỐNG để mở trực tiếp cho khách đến quầy (không cần đặt trước, không cọc 30%)."));

        final AlertDialog dlg = createBottomModal(root);
        int freeCount = 0;
        for (final SanCauLong c : DataStore.listSan) {
            if ("TRONG".equals(c.getTrangThai())) {
                freeCount++;
                AppCompatButton b = createOutlineButton(c.getTenSan() + " • " + formatMoney(c.getGiaMoiGio()) + "/giờ");
                b.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        showWalkInOpenCourtModal(c);
                    }
                });
                root.addView(b);
            }
        }
        if (freeCount == 0) root.addView(createMintNote("Hiện tại không có sân nào đang trống."));

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showWalkInOpenCourtModal(final SanCauLong court) {
        final int maxHrs = DataStore.getMaxConsecutiveWalkInHours(court.getId());
        final int h0 = DataStore.getNowPlayableHour();
        if (maxHrs <= 0) {
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_WARNING, "Chưa thể mở sân vãng lai",
                    new String[][]{{"Sân", court.getTenSan()}, {"Lý do", "Khung giờ hiện tại đã có khách đặt trước"}},
                    "Đã hiểu", null);
            return;
        }

        LinearLayout root = createModalRoot("Mở " + court.getTenSan() + " cho khách vãng lai");
        root.addView(createMintNote(String.format(Locale.US,
                "Bắt đầu từ %02d:00 hôm nay • tối đa %d giờ trống liên tiếp (trước giờ có đơn đặt trước).", h0, maxHrs)));

        root.addView(createFieldLabel("Tên khách vãng lai (bắt buộc)"));
        final EditText edtName = createStyledEditText("", "Nguyễn Văn A");
        root.addView(edtName);

        root.addView(createFieldLabel("Số điện thoại (9–11 chữ số để tích điểm VIP nếu có TK)"));
        final EditText edtPhone = createStyledEditText("", "09xxxxxxxx");
        edtPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        root.addView(edtPhone);

        final int[] chosenHours = {Math.min(2, maxHrs)};
        final boolean[] payUpfront = {false};

        final TextView tvPreviewFee = new TextView(this);
        tvPreviewFee.setTextColor(colBig());
        tvPreviewFee.setTextSize(18f);
        tvPreviewFee.setTypeface(null, Typeface.BOLD);
        tvPreviewFee.setPadding(0, dp(8), 0, dp(4));

        final TextView tvPayNote = createMintNote("Khách trả sau khi chơi xong (tiền sân + dịch vụ).");
        final LinearLayout walkQrWrap = new LinearLayout(this);
        walkQrWrap.setOrientation(LinearLayout.VERTICAL);
        walkQrWrap.setGravity(Gravity.CENTER_HORIZONTAL);

        final Runnable refreshWalkPreview = new Runnable() {
            @Override
            public void run() {
                int fee = 0;
                String today = DataStore.getRealTodayIso();
                for (int k = 0; k < chosenHours[0]; k++) {
                    fee += DataStore.getHourPrice(court, today, h0 + k);
                }
                tvPreviewFee.setText(String.format(Locale.US, "%02d:00 - %02d:00 (%d giờ)  •  %s",
                        h0, h0 + chosenHours[0], chosenHours[0], formatMoney(fee)));
                tvPayNote.setText(payUpfront[0]
                        ? "Khách trả trước toàn bộ tiền sân ngay khi mở sân (tiền mặt hoặc quét VietQR bên dưới)."
                        : "Khách trả sau khi chơi xong (tiền sân + dịch vụ).");
                walkQrWrap.removeAllViews();
                if (payUpfront[0]) {
                    walkQrWrap.addView(buildRealVietQrCardView(fee, "VANG LAI SAN " + court.getId()));
                }
            }
        };

        root.addView(createFieldLabel("Số giờ chơi"));
        ArrayList<String> hrItems = new ArrayList<>();
        for (int i = 1; i <= maxHrs; i++) hrItems.add(i + " giờ");
        root.addView(createStyledSpinner(hrItems, chosenHours[0] - 1, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                chosenHours[0] = position + 1;
                refreshWalkPreview.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        root.addView(createFieldLabel("Thời điểm thanh toán"));
        ArrayList<String> payOpts = new ArrayList<>(Arrays.asList(
                "Trả sau khi chơi xong", "Trả trước toàn bộ khi mở sân"));
        root.addView(createStyledSpinner(payOpts, 0, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                payUpfront[0] = (position == 1);
                refreshWalkPreview.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        root.addView(tvPreviewFee);
        root.addView(tvPayNote);
        root.addView(walkQrWrap);
        refreshWalkPreview.run();

        final AlertDialog dlg = createBottomModal(root);

        AppCompatButton btnStart = createPrimaryButton("Mở sân & Bắt đầu tính giờ");
        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = edtName.getText().toString().trim();
                String phone = edtPhone.getText().toString().replaceAll("\\s+", "");
                if (name.isEmpty() || !phone.matches("^\\d{9,11}$")) {
                    UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_WARNING,
                            "Thiếu thông tin khách vãng lai",
                            new String[][]{{"Gợi ý", "Vui lòng nhập Tên khách và SĐT hợp lệ (9–11 chữ số)"}},
                            "Kiểm tra lại", null);
                    return;
                }
                if (!"TRONG".equals(court.getTrangThai()) || chosenHours[0] > DataStore.getMaxConsecutiveWalkInHours(court.getId())) {
                    UiPopupHelper.showError(DaviesArenaActivity.this, "Không thể mở sân",
                            "Sân vừa có thay đổi trạng thái hoặc trùng giờ khách đặt trước.");
                    return;
                }

                String today = DataStore.getRealTodayIso();
                int fee = 0;
                for (int k = 0; k < chosenHours[0]; k++) {
                    fee += DataStore.getHourPrice(court, today, h0 + k);
                }

                final LichDatSan b = new LichDatSan(
                        DataStore.nextId(), court.getId(), court.getTenSan(),
                        name, phone, today, h0, h0 + chosenHours[0], fee, 0, "DANG_CHOI",
                        DataStore.listNhanVien.get(currentStaffIdx).getHoTen());
                b.setLaKhachVangLai(true);
                b.setTienTraTruoc(payUpfront[0] ? fee : 0);
                b.setStartTimeMillis(System.currentTimeMillis());

                DataStore.listLichDat.add(0, b);
                court.setTrangThai("DANG_CHOI");
                sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "DANG_CHOI");
                sqlHelper.createBookingAsync(court.getId(), today, h0, h0 + chosenHours[0],
                        b.getKhungGio(), fee, 0, "DANG_CHOI", true, name, phone, b.getTienTraTruoc(), "",
                        new SqlServerHelper.BookingIdCallback() {
                            @Override
                            public void onCreated(int sqlBookingId) {
                                b.setId(sqlBookingId);
                            }
                        });

                DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Mở sân vãng lai",
                        court.getTenSan() + " • " + name + " (" + phone + ") • " + chosenHours[0] + " giờ • "
                                + (payUpfront[0] ? "trả trước" : "trả sau"));

                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                        "Đã mở sân cho khách vãng lai",
                        new String[][]{
                                {"Sân", court.getTenSan()},
                                {"Khách vãng lai", name + " • " + phone},
                                {"Khung giờ", String.format(Locale.US, "%02d:00 - %02d:00", h0, h0 + chosenHours[0])},
                                {"Thanh toán", payUpfront[0] ? ("Đã thu trước " + formatMoney(fee)) : "Trả sau khi chơi xong"}
                        }, "Xong", null);
            }
        });
        root.addView(btnStart);

        AppCompatButton btnCancel = createOutlineButton("Hủy");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }

    private void handleStaffCourtClick(final SanCauLong court) {
        String st = court.getTrangThai();
        if ("TRONG".equals(st)) {
            showWalkInOpenCourtModal(court);
        } else if ("DA_DAT".equals(st)) {
            LichDatSan found = null;
            for (LichDatSan b : DataStore.listLichDat) {
                if (b.getMaSan() == court.getId() && "DA_COC".equals(b.getTrangThai())) {
                    found = b;
                    break;
                }
            }
            final LichDatSan booking = found;
            LinearLayout root = createModalRoot(court.getTenSan() + " – Đã đặt cọc 30%");
            root.addView(createMintNote(booking != null
                    ? (booking.getDisplayDateAndTime() + " • Khách: " + booking.getTenKhach() + " • Cọc " + formatMoney(booking.getTienCoc30()))
                    : "Khách đã đặt cọc 30% qua VietQR"));

            final AlertDialog dlg = createBottomModal(root);
            AppCompatButton btnCheckIn = createPrimaryButton("Check-in Mở sân");
            btnCheckIn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                    if (booking != null) executeCourtCheckIn(booking);
                }
            });
            root.addView(btnCheckIn);

            AppCompatButton btnClose = createOutlineButton("Đóng");
            btnClose.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });
            root.addView(btnClose);
            dlg.show();
        } else if ("DANG_CHOI".equals(st)) {
            LichDatSan active = findPlayingBookingForCourt(court.getId());
            if (active != null) showStaffPlayingControlModal(court, active);
        } else {
            UiPopupHelper.showInfo(this, "🛠️", "BẢO TRÌ SÂN", court.getTenSan() + " đang bảo trì",
                    court.getTenSan() + " hiện đang khóa để bảo trì lưới & vệ sinh thảm.");
        }
    }

    private LichDatSan findPlayingBookingForCourt(int courtId) {
        for (LichDatSan b : DataStore.listLichDat) {
            if (b.getMaSan() == courtId && "DANG_CHOI".equals(b.getTrangThai())) return b;
        }
        return null;
    }

    private void showStaffPlayingControlModal(final SanCauLong court, final LichDatSan booking) {
        LinearLayout root = createModalRoot(court.getTenSan() + " – Đang chơi");

        if (booking.isLaKhachVangLai()) {
            root.addView(createMintNote("🚶 Khách vãng lai: " + booking.getTenKhach() + " • " + booking.getSoDienThoai()
                    + " • " + (booking.getTienTraTruoc() > 0 ? "đã trả trước tiền sân" : "trả sau khi chơi xong")));
        }

        LinearLayout redBox = new LinearLayout(this);
        redBox.setOrientation(LinearLayout.VERTICAL);
        redBox.setGravity(Gravity.CENTER);
        redBox.setBackgroundResource(R.drawable.bg_badge_bad);
        redBox.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView tvTimer = new TextView(this);
        tvTimer.setTextColor(Color.parseColor("#DC2626"));
        tvTimer.setTextSize(32f);
        tvTimer.setTypeface(null, Typeface.BOLD);
        registerTimerView(tvTimer, booking.getStartTimeMillis());
        redBox.addView(tvTimer);

        TextView tvSlot = new TextView(this);
        tvSlot.setText(booking.getDisplayDateAndTime());
        tvSlot.setTextColor(Color.parseColor("#991B1B"));
        tvSlot.setTextSize(12.8f);
        redBox.addView(tvSlot);
        root.addView(redBox);

        root.addView(createSectionHeading("Dịch vụ đang gọi"));
        if (booking.serviceQtyMap.isEmpty()) {
            TextView tvNone = new TextView(this);
            tvNone.setText("Chưa gọi dịch vụ nào");
            tvNone.setTextColor(colMut());
            root.addView(tvNone);
        } else {
            for (Map.Entry<Integer, Integer> e : booking.serviceQtyMap.entrySet()) {
                DichVuKho dv = DataStore.findServiceById(e.getKey());
                if (dv != null && e.getValue() > 0) {
                    root.addView(createKeyValueRow(dv.getBieuTuong() + " " + dv.getTenMon() + " × " + e.getValue(),
                            formatMoney(e.getValue() * dv.getDonGia()), false));
                }
            }
        }

        final AlertDialog dlg = createBottomModal(root);

        AppCompatButton btnAddSvc = createOutlineButton("+ Thêm dịch vụ / nước uống");
        btnAddSvc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffAddServiceModal(court, booking);
            }
        });
        root.addView(btnAddSvc);

        AppCompatButton btnCheckout = createRedButton("Trả sân & Thanh toán (Check-out)");
        btnCheckout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffCheckoutBillModal(court, booking);
            }
        });
        root.addView(btnCheckout);

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showStaffAddServiceModal(final SanCauLong court, final LichDatSan booking) {
        LinearLayout root = createModalRoot("Thêm dịch vụ • " + court.getTenSan());
        final AlertDialog dlg = createBottomModal(root);

        for (final DichVuKho item : DataStore.listDichVu) {
            LinearLayout row = createHorizontalRow();
            row.setPadding(0, dp(6), 0, dp(6));
            row.addView(createProductThumbView(item, 44));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvN = new TextView(this);
            tvN.setText(item.getTenMon());
            tvN.setTextColor(colInk());
            tvN.setTypeface(null, Typeface.BOLD);
            info.addView(tvN);

            final TextView tvSub = new TextView(this);
            tvSub.setText(formatMoney(item.getDonGia()) + " • tồn " + item.getSoLuongTon());
            tvSub.setTextColor(colMut());
            tvSub.setTextSize(12f);
            info.addView(tvSub);
            row.addView(info);

            final int[] qty = {1};
            TextView btnM = createRoundCircleBtn("−");
            final TextView tvQ = new TextView(this);
            tvQ.setLayoutParams(new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
            tvQ.setGravity(Gravity.CENTER);
            tvQ.setText("1");
            tvQ.setTextColor(colInk());
            tvQ.setTypeface(null, Typeface.BOLD);
            TextView btnP = createRoundCircleBtn("+");

            btnM.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (qty[0] > 1) {
                        qty[0]--;
                        tvQ.setText(String.valueOf(qty[0]));
                    }
                }
            });
            btnP.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (qty[0] < item.getSoLuongTon()) {
                        qty[0]++;
                        tvQ.setText(String.valueOf(qty[0]));
                    }
                }
            });

            AppCompatButton btnAdd = createSmallButton("Thêm");
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            alp.leftMargin = dp(6);
            btnAdd.setLayoutParams(alp);
            btnAdd.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (item.getSoLuongTon() < qty[0]) {
                        UiPopupHelper.showError(DaviesArenaActivity.this, "Không đủ tồn kho",
                                item.getTenMon() + " chỉ còn tồn " + item.getSoLuongTon());
                        return;
                    }
                    item.setSoLuongTon(item.getSoLuongTon() - qty[0]);
                    sqlHelper.updateServiceAsync(item.getId(), item.getDonGia(), item.getSoLuongTon());
                    booking.addServiceItem(item, qty[0], true);
                    tvSub.setText(formatMoney(item.getDonGia()) + " • tồn " + item.getSoLuongTon());
                    DataStore.checkLowStockAndNotifyAdmin();
                }
            });

            row.addView(btnM);
            row.addView(tvQ);
            row.addView(btnP);
            row.addView(btnAdd);
            root.addView(row);
        }

        AppCompatButton btnBack = createOutlineButton("Quay lại");
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffPlayingControlModal(court, booking);
            }
        });
        root.addView(btnBack);
        dlg.show();
    }

    /**
     * Hóa đơn chốt tiền Check-out (tách chuẩn Đơn đặt trước có trừ cọc 30% vs Đơn khách vãng lai Section 12.3)
     */
    private void showStaffCheckoutBillModal(final SanCauLong court, final LichDatSan booking) {
        boolean isWalk = booking.isLaKhachVangLai();
        LinearLayout root = createModalRoot((isWalk ? "Hóa đơn khách vãng lai – " : "Hóa đơn chốt tiền – ") + court.getTenSan());

        if (isWalk) {
            root.addView(createMintNote("🚶 " + booking.getTenKhach() + " • " + booking.getSoDienThoai()));
        }

        int svcTotal = booking.getTienDichVu();
        int deduction = isWalk ? booking.getTienTraTruoc() : booking.getTienCoc30();
        final int due = Math.max(0, booking.getTienSan() + svcTotal - deduction);

        LinearLayout billBox = createSoftMintBox();
        billBox.addView(createKeyValueRow("[+] Tiền sân thực tế", formatMoney(booking.getTienSan()), false));
        billBox.addView(createKeyValueRow("[+] Tiền dịch vụ đã dùng", formatMoney(svcTotal), false));
        if (!isWalk) {
            billBox.addView(createKeyValueRow("[-] Khấu trừ tiền cọc 30%", "-" + formatMoney(booking.getTienCoc30()), false));
        } else if (booking.getTienTraTruoc() > 0) {
            billBox.addView(createKeyValueRow("[-] Đã thanh toán trước", "-" + formatMoney(booking.getTienTraTruoc()), false));
        }
        billBox.addView(createKeyValueRow("[=] TỔNG CẦN THU THÊM", formatMoney(due), true));
        root.addView(billBox);

        if (due > 0) {
            root.addView(buildRealVietQrCardView(due, "THANH TOAN SAN " + court.getId()));
        }

        root.addView(createFieldLabel("Nhân viên thu ngân"));
        final ArrayList<String> staffNames = new ArrayList<>();
        for (NhanVienUyTin nv : DataStore.listNhanVien) staffNames.add(nv.getHoTen());
        root.addView(createStyledSpinner(staffNames, selectedCashierIdx, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedCashierIdx = position;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        final AlertDialog dlg = createBottomModal(root);

        AppCompatButton btnFinish = createPrimaryButton("Hoàn tất thu tiền");
        btnFinish.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int coc = booking.isLaKhachVangLai() ? 0 : booking.getTienCoc30();
                int counter = booking.isLaKhachVangLai() ? booking.getTienSan() : Math.max(0, booking.getTienSan() - coc);
                int svc = booking.getTienDichVu();

                DataStore.doanhThuTaiQuay += counter;
                DataStore.doanhThuDichVu += svc;
                booking.setTrangThai("HOAN_THANH");
                String cashierName = staffNames.get(selectedCashierIdx);
                booking.setNhanVienThu(cashierName);
                court.setTrangThai("TRONG");
                sqlHelper.updateCourtAsync(court.getId(), court.getGiaMoiGio(), "TRONG");
                sqlHelper.updateBookingStatusAsync(booking.getId(), "HOAN_THANH", -1, -1,
                        booking.getMaSan(), booking.getNgayIso(), booking.getGioTu());

                // Cập nhật số lượng bán chạy
                for (Map.Entry<Integer, Integer> e : booking.serviceQtyMap.entrySet()) {
                    DichVuKho dv = DataStore.findServiceById(e.getKey());
                    if (dv != null) dv.addDaBan(e.getValue());
                }

                // Tích điểm VIP (+10 điểm/giờ): Khách vãng lai chỉ được tích khi SĐT trùng tài khoản khách hàng (Section 12.4)
                int vipAdd = 0;
                String phone = booking.getSoDienThoai();
                boolean matchedAccount = !booking.isLaKhachVangLai()
                        || DataStore.vipPointsByPhone.containsKey(phone)
                        || phone.equals(DataStore.currentCustomerPhone);
                if (matchedAccount) {
                    vipAdd = booking.getSoGio() * 10;
                    int prevPts = DataStore.vipPointsByPhone.containsKey(phone) ? DataStore.vipPointsByPhone.get(phone) : DataStore.customerVipPoints;
                    DataStore.vipPointsByPhone.put(phone, prevPts + vipAdd);
                    if (phone.equals(DataStore.currentCustomerPhone)) {
                        DataStore.customerVipPoints += vipAdd;
                    }
                    notifyRoleWithPush("CUSTOMER", "Hóa đơn hoàn tất (+" + vipAdd + " điểm VIP)",
                            "Cảm ơn bạn đã chơi tại " + court.getTenSan() + ". Hãy đánh giá nhân viên phục vụ!");
                }

                String invCode = DataStore.nextInvoiceCode();
                DataStore.listTatCaHoaDon.add(0, new DataStore.HoaDonChiTiet(
                        invCode, DataStore.getRealTodayIso(), court.getId(), court.getTenSan(),
                        booking.getGioTu(), booking.getGioDen(), booking.getTenKhach(), booking.getSoDienThoai(),
                        booking.isLaKhachVangLai(), selectedCashierIdx, cashierName,
                        coc, counter, svc, booking.getChiTietDichVu().isEmpty() ? "Không gọi dịch vụ" : booking.getChiTietDichVu()));

                sqlHelper.createInvoiceAsync(invCode, DataStore.getRealTodayIso(), court.getTenSan(),
                        booking.getTienSan(), svc, coc, counter, booking.isLaKhachVangLai(),
                        booking.getTenKhach(), booking.getSoDienThoai(), vipAdd);

                DataStore.addAuditLog(sqlHelper, cashierName, "Nhân viên", "Trả sân & thu tiền",
                        invCode + " • " + court.getTenSan() + " • Thu thêm " + formatMoney(due));
                DataStore.checkLowStockAndNotifyAdmin();

                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                        "Đã hoàn tất Check-out!",
                        new String[][]{
                                {"Mã hóa đơn", invCode},
                                {"Thu thêm tại quầy", formatMoney(due)},
                                {"Thu ngân", cashierName}
                        }, "Xong", null);
            }
        });
        root.addView(btnFinish);

        AppCompatButton btnBack = createOutlineButton("Quay lại");
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showStaffPlayingControlModal(court, booking);
            }
        });
        root.addView(btnBack);
        dlg.show();
    }

    /**
     * Chuông Nhân viên: Duyệt Yêu cầu gia hạn + Giao đơn gọi nước + Thông báo (Section 5.5)
     */
    private void showStaffOrdersAndExtensionsModal() {
        for (DataStore.RoleNotification n : DataStore.listRoleNotes) {
            if ("STAFF".equalsIgnoreCase(n.targetRole)) n.read = true;
        }
        updateHeaderBellBadge();

        LinearLayout root = createModalRoot("Đơn gọi nước & Yêu cầu gia hạn");
        final AlertDialog dlg = createBottomModal(root);

        // 1. Yêu cầu gia hạn
        for (final DataStore.YeuCauGiaHan ext : DataStore.listGiaHan) {
            LinearLayout eCard = createSoftMintBox();
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) eCard.getLayoutParams();
            lp.bottomMargin = dp(8);
            eCard.setLayoutParams(lp);

            LinearLayout top = createHorizontalRow();
            TextView tvT = new TextView(this);
            tvT.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvT.setText("⏱ Gia hạn Sân " + ext.courtId + " (+" + ext.extraMinutes + " phút)");
            tvT.setTextColor(colInk());
            tvT.setTypeface(null, Typeface.BOLD);
            top.addView(tvT);
            top.addView(createStatusPill(
                    "WAIT".equals(ext.status) ? "Chờ duyệt" : ("OK".equals(ext.status) ? "Đã duyệt" : "Từ chối"),
                    "WAIT".equals(ext.status) ? "CHO_DUYET" : ("OK".equals(ext.status) ? "DA_COC" : "DA_HUY")));
            eCard.addView(top);

            if ("WAIT".equals(ext.status)) {
                LinearLayout act = new LinearLayout(this);
                act.setOrientation(LinearLayout.HORIZONTAL);
                act.setPadding(0, dp(6), 0, 0);

                AppCompatButton btnYes = createSmallButton("Đồng ý");
                LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(38), 1f);
                l1.rightMargin = dp(8);
                btnYes.setLayoutParams(l1);
                btnYes.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        handleExtensionDecision(ext, true);
                    }
                });

                AppCompatButton btnNo = createOutlineButton("Từ chối");
                btnNo.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
                btnNo.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        handleExtensionDecision(ext, false);
                    }
                });
                act.addView(btnYes);
                act.addView(btnNo);
                eCard.addView(act);
            }
            root.addView(eCard);
        }

        // 2. Đơn gọi nước
        root.addView(createSectionHeading("Đơn gọi nước của khách"));
        if (DataStore.listDonDichVu.isEmpty()) {
            root.addView(createMintNote("Chưa có đơn gọi nước nào."));
        } else {
            for (final DataStore.DonGoiDichVu o : DataStore.listDonDichVu) {
                LinearLayout oCard = createSoftMintBox();
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) oCard.getLayoutParams();
                lp.bottomMargin = dp(8);
                oCard.setLayoutParams(lp);

                LinearLayout top = createHorizontalRow();
                TextView tvCourt = new TextView(this);
                tvCourt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                tvCourt.setText(o.tenSan + " • " + o.thoiGianGoi);
                tvCourt.setTextColor(colInk());
                tvCourt.setTypeface(null, Typeface.BOLD);
                top.addView(tvCourt);
                top.addView(createStatusPill("WAIT".equals(o.trangThai) ? "Chờ giao" : "Đã giao",
                        "WAIT".equals(o.trangThai) ? "CHO_DUYET" : "DA_COC"));
                oCard.addView(top);

                for (Map.Entry<Integer, Integer> e : o.items.entrySet()) {
                    DichVuKho dv = DataStore.findServiceById(e.getKey());
                    if (dv != null) {
                        oCard.addView(createKeyValueRow(dv.getTenMon() + " × " + e.getValue(),
                                formatMoney(e.getValue() * dv.getDonGia()), false));
                    }
                }
                if (!o.ghiChu.isEmpty()) oCard.addView(createMintNote("📝 " + o.ghiChu));
                oCard.addView(createKeyValueRow("QR".equals(o.payMethod) ? "Đã thanh toán VietQR" : "Cộng vào bill sân",
                        formatMoney(o.tongTien), true));

                if ("WAIT".equals(o.trangThai)) {
                    AppCompatButton btnDeliver = createPrimaryButton("Xác nhận giao đồ");
                    btnDeliver.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dlg.dismiss();
                            handleDeliverDrinkOrder(o);
                        }
                    });
                    oCard.addView(btnDeliver);
                }
                root.addView(oCard);
            }
        }

        // 3. Thông báo nhân viên gần đây
        int nShown = 0;
        for (DataStore.RoleNotification n : DataStore.listRoleNotes) {
            if ("STAFF".equalsIgnoreCase(n.targetRole) && nShown < 5) {
                if (nShown == 0) root.addView(createSectionHeading("Thông báo gần đây"));
                nShown++;
                root.addView(createMintNote("🔔 " + n.title + " (" + n.timeStr + "): " + n.message));
            }
        }

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                renderScreen();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void handleExtensionDecision(DataStore.YeuCauGiaHan ext, boolean approve) {
        LichDatSan b = DataStore.findBookingById(ext.bookingId);
        if (b == null) return;
        SanCauLong c = DataStore.findCourtById(b.getMaSan());

        if (approve) {
            if (DataStore.isHourBusy(b.getMaSan(), b.getNgayIso(), b.getEndHourOccupied(), b.getId())) {
                ext.status = "NO";
                notifyRoleWithPush("CUSTOMER", "Gia hạn không thành công", "Khung giờ kế tiếp đã có người đặt.");
                UiPopupHelper.showWarning(this, "Không thể gia hạn", "Sân đã có người đặt giờ kế tiếp.");
                return;
            }
            int addFee = Math.round(DataStore.getHourPrice(c, b.getNgayIso(), b.getEndHourOccupied()) * ext.extraMinutes / 60f);
            b.setPhutGiaHan(b.getPhutGiaHan() + ext.extraMinutes);
            b.setTienSan(b.getTienSan() + addFee);
            ext.status = "OK";
            sqlHelper.updateBookingStatusAsync(b.getId(), b.getTrangThai(), b.getPhutGiaHan(), b.getTienSan(),
                    b.getMaSan(), b.getNgayIso(), b.getGioTu());
            notifyRoleWithPush("CUSTOMER", "Gia hạn thành công!",
                    b.getTenSan() + " +" + ext.extraMinutes + " phút • phụ thu " + formatMoney(addFee));
            DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Gia hạn giờ chơi",
                    "Đơn #" + b.getId() + " +" + ext.extraMinutes + " phút");
            renderScreen();
            UiPopupHelper.showRows(this, UiPopupHelper.TYPE_SUCCESS, "Đã duyệt gia hạn",
                    new String[][]{{"Sân", b.getTenSan()}, {"Phụ thu", formatMoney(addFee)}}, "Xong", null);
        } else {
            ext.status = "NO";
            notifyRoleWithPush("CUSTOMER", "Gia hạn bị từ chối", b.getTenSan() + " không thể chơi thêm giờ.");
            renderScreen();
        }
    }

    private void handleDeliverDrinkOrder(DataStore.DonGoiDichVu o) {
        for (Map.Entry<Integer, Integer> e : o.items.entrySet()) {
            DichVuKho dv = DataStore.findServiceById(e.getKey());
            if (dv == null || dv.getSoLuongTon() < e.getValue()) {
                UiPopupHelper.showError(this, "Không đủ tồn kho",
                        (dv != null ? dv.getTenMon() : "Món") + " không đủ số lượng tồn trong kho!");
                return;
            }
        }
        LichDatSan playing = findPlayingBookingForCourt(o.courtId);
        for (Map.Entry<Integer, Integer> e : o.items.entrySet()) {
            DichVuKho dv = DataStore.findServiceById(e.getKey());
            if (dv != null) {
                dv.setSoLuongTon(dv.getSoLuongTon() - e.getValue());
                sqlHelper.updateServiceAsync(dv.getId(), dv.getDonGia(), dv.getSoLuongTon());
                if (playing != null && "BILL".equals(o.payMethod)) {
                    playing.addServiceItem(dv, e.getValue(), true);
                } else {
                    dv.addDaBan(e.getValue());
                }
            }
        }
        if ("QR".equals(o.payMethod)) {
            DataStore.doanhThuDichVu += o.tongTien;
        }
        o.trangThai = "DONE";
        notifyRoleWithPush("CUSTOMER", "Đã giao đồ tận sân", "Đơn gọi nước " + o.tenSan + " đã được giao.");
        DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Giao đồ tận sân",
                o.tenSan + " • " + formatMoney(o.tongTien));
        DataStore.checkLowStockAndNotifyAdmin();
        renderScreen();

        UiPopupHelper.showRows(this, UiPopupHelper.TYPE_SUCCESS, "Đã xác nhận giao đồ",
                new String[][]{{"Sân", o.tenSan}, {"Tổng tiền", formatMoney(o.tongTien)}}, "Xong", null);
    }

    /**
     * Tab 1 Nhân viên: Duyệt cọc (hỗ trợ xác nhận cả chuỗi đặt cố định hàng tuần Section 5.1)
     */
    private void renderStaffPendingDepositTab() {
        setHeaderContent("Duyệt cọc", "Xác nhận khách đã chuyển khoản VietQR", null);

        ArrayList<LichDatSan> pendList = new ArrayList<>();
        for (LichDatSan b : DataStore.listLichDat) {
            if ("CHO_DUYET".equals(b.getTrangThai())) pendList.add(b);
        }

        if (pendList.isEmpty()) {
            LinearLayout card = createCard();
            TextView tv = new TextView(this);
            tv.setText("Không có đơn nào chờ duyệt 🎉");
            tv.setTextColor(colInk());
            tv.setTextSize(14.5f);
            card.addView(tv);
            containerDynamicBody.addView(card);
            return;
        }

        for (final LichDatSan b : pendList) {
            LinearLayout card = createCard();
            LinearLayout top = createHorizontalRow();
            TextView tvT = new TextView(this);
            tvT.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvT.setText(String.format(Locale.US, "%s • %02d:00-%02d:00", b.getTenSan(), b.getGioTu(), b.getGioDen()));
            tvT.setTextColor(colInk());
            tvT.setTextSize(15.5f);
            tvT.setTypeface(null, Typeface.BOLD);
            top.addView(tvT);
            top.addView(createStatusPill("Chờ xác nhận cọc", "CHO_DUYET"));
            card.addView(top);

            card.addView(createKeyValueRow("Khách hàng", b.getTenKhach() + " (" + b.getSoDienThoai() + ")", false));
            card.addView(createKeyValueRow("Ngày chơi", DataStore.formatIsoToVN(b.getNgayIso())
                    + (b.getMaChuoiCoDinh() != null ? " • Chuỗi cố định" : ""), false));
            card.addView(createKeyValueRow("Nội dung CK", "COC SAN " + b.getMaSan() + " " + b.getSoDienThoai(), false));
            card.addView(createKeyValueRow("Cọc cần nhận", formatMoney(b.getTienCoc30()), true));

            AppCompatButton btnConfirm = createPrimaryButton("Xác nhận đã nhận cọc 30%");
            btnConfirm.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirmDepositBookingOrSeries(b);
                }
            });
            card.addView(btnConfirm);
            containerDynamicBody.addView(card);
        }
    }

    private void confirmDepositBookingOrSeries(LichDatSan target) {
        ArrayList<LichDatSan> group = new ArrayList<>();
        if (target.getMaChuoiCoDinh() != null && !target.getMaChuoiCoDinh().isEmpty()) {
            for (LichDatSan x : DataStore.listLichDat) {
                if (target.getMaChuoiCoDinh().equals(x.getMaChuoiCoDinh()) && "CHO_DUYET".equals(x.getTrangThai())) {
                    group.add(x);
                }
            }
        } else {
            group.add(target);
        }

        String today = DataStore.getRealTodayIso();
        int sumDep = 0;
        for (LichDatSan x : group) {
            x.setTrangThai("DA_COC");
            sumDep += x.getTienCoc30();
            DataStore.doanhThuCocQR += x.getTienCoc30();
            sqlHelper.updateBookingStatusAsync(x.getId(), "DA_COC", -1, -1, x.getMaSan(), x.getNgayIso(), x.getGioTu());
            SanCauLong c = DataStore.findCourtById(x.getMaSan());
            if (c != null && today.equals(x.getNgayIso()) && "TRONG".equals(c.getTrangThai())) {
                c.setTrangThai("DA_DAT");
                sqlHelper.updateCourtAsync(c.getId(), c.getGiaMoiGio(), "DA_DAT");
            }
        }

        notifyRoleWithPush("CUSTOMER", "Đã xác nhận cọc 30%",
                group.size() > 1
                        ? ("Chuỗi " + group.size() + " buổi của bạn đã được giữ chỗ!")
                        : (target.getTenSan() + " • " + String.format(Locale.US, "%02d:00", target.getGioTu()) + " đã giữ chỗ!"));
        DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Xác nhận cọc 30%",
                "Đơn #" + target.getId() + (group.size() > 1 ? " (" + group.size() + " buổi)" : ""));
        renderScreen();

        UiPopupHelper.showRows(this, UiPopupHelper.TYPE_SUCCESS, "Đã xác nhận nhận cọc 30%",
                new String[][]{
                        {"Sân", target.getTenSan() + (group.size() > 1 ? " • " + group.size() + " buổi" : "")},
                        {"Tổng tiền cọc", formatMoney(sumDep)}
                }, "Hoàn tất", null);
    }

    /**
     * Tab 2 Nhân viên: Ca trực + Điểm danh + Kiểm kê kho cuối ca + Kết ca bàn giao (Section 5.6)
     */
    private void renderStaffShiftTab() {
        setHeaderContent("Ca trực", "Xem lịch, điểm danh & kết ca bàn giao", null);

        LinearLayout filterCard = createCard();
        TextView tvDate = createSelectorBox("📅  Ngày trực: " + DataStore.formatIsoToVN(staffShiftDateIso));
        tvDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openIsoDatePicker(staffShiftDateIso, false, new IsoDateCallback() {
                    @Override
                    public void onPicked(String iso) {
                        staffShiftDateIso = iso;
                        renderScreen();
                    }
                });
            }
        });
        filterCard.addView(tvDate);

        // Thanh 7 ngày trong tuần của ngày đang chọn
        int di = DataStore.getMondayDayIndex(staffShiftDateIso);
        String monIso = DataStore.addDaysIso(staffShiftDateIso, -di);
        LinearLayout wkRow = new LinearLayout(this);
        wkRow.setOrientation(LinearLayout.HORIZONTAL);
        wkRow.setPadding(0, dp(10), 0, dp(6));

        for (int i = 0; i < 7; i++) {
            final String dIso = DataStore.addDaysIso(monIso, i);
            boolean active = dIso.equals(staffShiftDateIso);
            String dayNum = dIso.substring(8);

            TextView btnDay = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
            if (i < 6) lp.rightMargin = dp(4);
            btnDay.setLayoutParams(lp);
            btnDay.setGravity(Gravity.CENTER);
            btnDay.setText(DataStore.DAYS_SHORT[i] + "\n" + dayNum);
            btnDay.setTextSize(11f);
            btnDay.setTypeface(null, Typeface.BOLD);
            btnDay.setTextColor(active ? Color.WHITE : colInk());

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12));
            bg.setColor(active ? Color.parseColor("#10B981") : colInputBg());
            bg.setStroke(dp(1), active ? Color.parseColor("#10B981") : colBorder());
            btnDay.setBackground(bg);
            btnDay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    staffShiftDateIso = dIso;
                    renderScreen();
                }
            });
            wkRow.addView(btnDay);
        }
        filterCard.addView(wkRow);

        LinearLayout swRow = createHorizontalRow();
        TextView tvSw = new TextView(this);
        tvSw.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvSw.setText("Chỉ xem ca của tôi");
        tvSw.setTextColor(colInk());
        tvSw.setTypeface(null, Typeface.BOLD);
        swRow.addView(tvSw);

        Switch swMine = new Switch(this);
        swMine.setChecked(staffOnlyMyShifts);
        swMine.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                staffOnlyMyShifts = isChecked;
                renderScreen();
            }
        });
        swRow.addView(swMine);
        filterCard.addView(swRow);
        containerDynamicBody.addView(filterCard);

        // 3 thẻ Ca Sáng / Ca Chiều / Ca Tối lấy trực tiếp từ lịch phân ca của Chủ sân
        DataStore.ShiftDaySchedule daySch = DataStore.listLichPhanCa.get(di);
        int shown = 0;
        for (int s = 0; s < 3; s++) {
            final int slotIdx = s;
            final int assignedStaffIdx = daySch.staffIndices[s];
            if (staffOnlyMyShifts && assignedStaffIdx != currentStaffIdx) continue;
            shown++;

            final String attKey = staffShiftDateIso + "|" + slotIdx;
            final boolean attended = DataStore.shiftAttendanceKeys.contains(attKey);
            final NhanVienUyTin nv = DataStore.listNhanVien.get(assignedStaffIdx);

            LinearLayout sCard = createCard();
            LinearLayout top = createHorizontalRow();
            TextView tvShift = new TextView(this);
            tvShift.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvShift.setText(DataStore.SHIFT_SLOTS[s][0] + " • " + DataStore.SHIFT_SLOTS[s][1]);
            tvShift.setTextColor(colInk());
            tvShift.setTextSize(15f);
            tvShift.setTypeface(null, Typeface.BOLD);
            top.addView(tvShift);
            top.addView(createStatusPill(attended ? "Đã điểm danh" : "Chưa điểm danh",
                    attended ? "DA_COC" : "CHO_DUYET"));
            sCard.addView(top);

            TextView tvWho = new TextView(this);
            tvWho.setText("👤 " + nv.getHoTen() + (assignedStaffIdx == currentStaffIdx ? " (bạn)" : "")
                    + (!daySch.ghiChuCa.isEmpty() ? " • " + daySch.ghiChuCa : ""));
            tvWho.setTextColor(colMut());
            tvWho.setPadding(0, dp(4), 0, 0);
            sCard.addView(tvWho);

            sCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showShiftAttendanceModal(slotIdx, assignedStaffIdx, attKey);
                }
            });
            containerDynamicBody.addView(sCard);
        }
        if (shown == 0) {
            LinearLayout empty = createCard();
            TextView tv = new TextView(this);
            tv.setText("Bạn không có ca trực nào trong ngày này.");
            tv.setTextColor(colMut());
            empty.addView(tv);
            containerDynamicBody.addView(empty);
        }

        // Thẻ Doanh thu tạm tính ca hiện tại + Kiểm kê kho cuối ca + Kết ca
        containerDynamicBody.addView(createSectionHeading("Doanh thu tạm tính ca hiện tại"));
        String today = DataStore.getRealTodayIso();
        int cocToday = 0, counterToday = 0, svcToday = 0, doneCount = 0;
        for (DataStore.HoaDonChiTiet hd : DataStore.listTatCaHoaDon) {
            if (today.equals(hd.ngayIso)) {
                cocToday += hd.tienCocQR;
                counterToday += hd.tienThuTaiQuay;
                svcToday += hd.tienDichVu;
                doneCount++;
            }
        }
        final int totalShift = cocToday + counterToday + svcToday;

        LinearLayout revCard = createCard();
        revCard.addView(createKeyValueRow("Cọc VietQR", formatMoney(cocToday), false));
        revCard.addView(createKeyValueRow("Thu tại quầy", formatMoney(counterToday), false));
        revCard.addView(createKeyValueRow("Dịch vụ & Nước", formatMoney(svcToday), false));
        revCard.addView(createKeyValueRow("Số đơn hoàn thành", String.valueOf(doneCount), false));
        revCard.addView(createKeyValueRow("Tổng cộng ca", formatMoney(totalShift), true));

        AppCompatButton btnStock = createOutlineButton("📦 Kiểm kê kho cuối ca");
        btnStock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStaffStockCheckModal();
            }
        });
        revCard.addView(btnStock);

        AppCompatButton btnCloseShift = createRedButton(DataStore.daKetCaHomNay ? "✅ Ca đã kết" : "Kết ca & Bàn giao Quản lý");
        btnCloseShift.setEnabled(!DataStore.daKetCaHomNay);
        btnCloseShift.setAlpha(DataStore.daKetCaHomNay ? 0.55f : 1f);
        btnCloseShift.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCloseShiftConfirmModal(totalShift);
            }
        });
        revCard.addView(btnCloseShift);
        containerDynamicBody.addView(revCard);
    }

    private void showShiftAttendanceModal(int slotIdx, int assignedStaffIdx, final String attKey) {
        LinearLayout root = createModalRoot(DataStore.SHIFT_SLOTS[slotIdx][0] + " • " + DataStore.SHIFT_SLOTS[slotIdx][1]);
        NhanVienUyTin nv = DataStore.listNhanVien.get(assignedStaffIdx);
        root.addView(createMintNote("Ngày " + DataStore.formatIsoToVN(staffShiftDateIso) + " • Nhân viên trực: " + nv.getHoTen()));

        final AlertDialog dlg = createBottomModal(root);
        if (assignedStaffIdx == currentStaffIdx) {
            if (DataStore.shiftAttendanceKeys.contains(attKey)) {
                root.addView(createMintNote("✅ Bạn đã điểm danh nhận ca này."));
            } else {
                AppCompatButton btnAtt = createPrimaryButton("Điểm danh / Nhận ca");
                btnAtt.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        DataStore.shiftAttendanceKeys.add(attKey);
                        DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Điểm danh ca", attKey);
                        dlg.dismiss();
                        renderScreen();
                        UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                                "Điểm danh thành công",
                                new String[][]{{"Nhân viên", currentUserName}, {"Thời gian", DataStore.nowHHmm()}},
                                "Hoàn tất", null);
                    }
                });
                root.addView(btnAtt);
            }
        } else {
            root.addView(createMintNote("Đây không phải ca của bạn nên chỉ có quyền xem."));
        }

        AppCompatButton btnClose = createOutlineButton("Đóng");
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnClose);
        dlg.show();
    }

    private void showStaffStockCheckModal() {
        LinearLayout root = createModalRoot("📦 Kiểm kê kho cuối ca");
        root.addView(createMintNote("Nhập số đếm thực tế tại quầy. Bỏ trống nếu khớp với hệ thống."));

        final Map<Integer, EditText> inputs = new LinkedHashMap<>();
        for (DichVuKho x : DataStore.listDichVu) {
            LinearLayout row = createHorizontalRow();
            row.setPadding(0, dp(6), 0, dp(6));

            TextView tv = new TextView(this);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tv.setText(x.getTenMon() + "\nHệ thống: " + x.getSoLuongTon() + " " + x.getDonVi());
            tv.setTextColor(colInk());
            tv.setTextSize(13f);
            row.addView(tv);

            EditText edt = createStyledEditText("", String.valueOf(x.getSoLuongTon()));
            edt.setInputType(InputType.TYPE_CLASS_NUMBER);
            edt.setLayoutParams(new LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT));
            inputs.put(x.getId(), edt);
            row.addView(edt);
            root.addView(row);
        }

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnOk = createPrimaryButton("Xác nhận kiểm kê");
        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DataStore.StockCheckRecord rec = new DataStore.StockCheckRecord();
                rec.timeStr = DataStore.nowHHmm();
                rec.staffName = DataStore.listNhanVien.get(currentStaffIdx).getHoTen();

                StringBuilder diffSummary = new StringBuilder();
                for (DichVuKho x : DataStore.listDichVu) {
                    EditText edt = inputs.get(x.getId());
                    if (edt == null) continue;
                    String raw = edt.getText().toString().trim();
                    if (!raw.isEmpty()) {
                        try {
                            int actual = Math.max(0, Integer.parseInt(raw));
                            if (actual != x.getSoLuongTon()) {
                                int delta = actual - x.getSoLuongTon();
                                String dStr = (delta > 0 ? "+" : "") + delta;
                                rec.deltas.add(new String[]{x.getTenMon(), dStr + " (tồn mới: " + actual + ")"});
                                if (diffSummary.length() > 0) diffSummary.append("; ");
                                diffSummary.append(x.getTenMon()).append(" ").append(dStr);
                                x.setSoLuongTon(actual);
                                sqlHelper.updateServiceAsync(x.getId(), x.getDonGia(), actual);
                            }
                        } catch (Exception ignored) {}
                    }
                }
                DataStore.listStockChecks.add(0, rec);
                DataStore.addAuditLog(sqlHelper, rec.staffName, "Nhân viên", "Kiểm kê kho cuối ca",
                        rec.deltas.isEmpty() ? "Khớp 100% hệ thống" : diffSummary.toString());
                DataStore.checkLowStockAndNotifyAdmin();
                dlg.dismiss();
                renderScreen();

                if (!rec.deltas.isEmpty()) {
                    notifyRoleWithPush("ADMIN", "Kiểm kê kho có chênh lệch", diffSummary.toString());
                    UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_WARNING,
                            "Kho có chênh lệch – Đã điều chỉnh",
                            rec.deltas.toArray(new String[0][]), "Đã ghi nhận", null);
                } else {
                    UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                            "Kho khớp hệ thống 100%",
                            new String[][]{{"Người kiểm", rec.staffName}, {"Thời gian", rec.timeStr}},
                            "Hoàn tất", null);
                }
            }
        });
        root.addView(btnOk);

        AppCompatButton btnCancel = createOutlineButton("Hủy");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }

    private void showCloseShiftConfirmModal(final int totalShift) {
        LinearLayout root = createModalRoot("Xác nhận kết ca & bàn giao");
        root.addView(createMintNote("Tổng doanh thu ca: " + formatMoney(totalShift)
                + ". Sau khi kết ca, dữ liệu doanh thu sẽ được chốt bàn giao cho Chủ sân / Quản lý."));

        final AlertDialog dlg = createBottomModal(root);
        AppCompatButton btnConfirm = createRedButton("Xác nhận kết ca");
        btnConfirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DataStore.daKetCaHomNay = true;
                notifyRoleWithPush("ADMIN", "Nhân viên đã kết ca",
                        currentUserName + " đã bàn giao doanh thu ca: " + formatMoney(totalShift));
                DataStore.addAuditLog(sqlHelper, currentUserName, "Nhân viên", "Kết ca & bàn giao",
                        "Tổng bàn giao " + formatMoney(totalShift));
                dlg.dismiss();
                renderScreen();
                UiPopupHelper.showRows(DaviesArenaActivity.this, UiPopupHelper.TYPE_SUCCESS,
                        "Đã kết ca & bàn giao Quản lý",
                        new String[][]{{"Nhân viên", currentUserName}, {"Tổng doanh thu", formatMoney(totalShift)}},
                        "Hoàn tất", null);
            }
        });
        root.addView(btnConfirm);

        AppCompatButton btnCancel = createOutlineButton("Hủy");
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        root.addView(btnCancel);
        dlg.show();
    }

    /**
     * Tab 3 Nhân viên: Điểm uy tín của tôi (Chỉ xem, hiện cả phản hồi của Chủ sân Section 5.7)
     */
    private void renderStaffReputationTab() {
        setHeaderContent("Điểm uy tín của tôi", "Chỉ xem – không chỉnh sửa", null);

        LinearLayout scoreCard = createCard();
        scoreCard.setGravity(Gravity.CENTER_HORIZONTAL);

        ArrayList<String> names = new ArrayList<>();
        for (NhanVienUyTin nv : DataStore.listNhanVien) names.add(nv.getHoTen());
        scoreCard.addView(createStyledSpinner(names, currentStaffIdx, new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position != currentStaffIdx) {
                    currentStaffIdx = position;
                    renderScreen();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        }));

        NhanVienUyTin me = DataStore.listNhanVien.get(currentStaffIdx);
        TextView tvScore = new TextView(this);
        tvScore.setGravity(Gravity.CENTER);
        tvScore.setText(String.format(Locale.US, "%.1f / 5.0 ⭐", me.getDiemTrungBinh()));
        tvScore.setTextColor(colBig());
        tvScore.setTextSize(34f);
        tvScore.setTypeface(null, Typeface.BOLD);
        tvScore.setPadding(0, dp(10), 0, dp(2));
        scoreCard.addView(tvScore);

        TextView tvVotes = new TextView(this);
        tvVotes.setText(me.getSoLuotDanhGia() + " lượt đánh giá");
        tvVotes.setTextColor(colMut());
        scoreCard.addView(tvVotes);
        containerDynamicBody.addView(scoreCard);

        containerDynamicBody.addView(createSectionHeading("Lời khen & góp ý"));
        int cnt = 0;
        for (DataStore.ReviewItem r : DataStore.listReview) {
            if (r.staffIndex == currentStaffIdx) {
                cnt++;
                containerDynamicBody.addView(buildReviewCardView(r, false, null));
            }
        }
        if (cnt == 0) {
            LinearLayout c = createCard();
            TextView tv = new TextView(this);
            tv.setText("Chưa có đánh giá nào.");
            tv.setTextColor(colMut());
            c.addView(tv);
            containerDynamicBody.addView(c);
        }
    }

    // ==================== CÁC COMPONENT UI DÙNG CHUNG CHO TOÀN APP ====================

    public interface OnSegmentSelectListener {
        void onSelect(int idx);
    }

    public interface IsoDateCallback {
        void onPicked(String iso);
    }

    public void openIsoDatePicker(String initialIso, boolean minToday, final IsoDateCallback cb) {
        String[] p = initialIso.split("-");
        int y = Integer.parseInt(p[0]);
        int m = Integer.parseInt(p[1]) - 1;
        int d = Integer.parseInt(p[2]);

        DatePickerDialog dlg = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                cb.onPicked(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
            }
        }, y, m, d);
        if (minToday) {
            dlg.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        }
        dlg.show();
    }

    public View buildRealVietQrCardView(int amountVnd, String memo) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(0, dp(6), 0, dp(8));

        Bitmap qrBmp = VietQrGenerator.generateVietQrBitmap(
                DataStore.bankBin, DataStore.bankAccountNo, amountVnd, memo, dp(196));

        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(194), dp(194));
        lp.bottomMargin = dp(6);
        iv.setLayoutParams(lp);
        iv.setImageBitmap(qrBmp);
        wrap.addView(iv);

        TextView badge = createStatusPill("VietQR Napas247 • " + DataStore.bankShortName, "DA_COC");
        wrap.addView(badge);
        return wrap;
    }

    public View buildCourtGridView(final boolean isCustomerMode) {
        LinearLayout gridWrapper = new LinearLayout(this);
        gridWrapper.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < DataStore.listSan.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i + 2 < DataStore.listSan.size()) rowLp.bottomMargin = dp(12);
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

    private View buildSingleCourtTile(final SanCauLong court, final boolean isCustomerMode, boolean rightMargin) {
        FrameLayout tile = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightMargin) lp.rightMargin = dp(12);
        tile.setLayoutParams(lp);
        tile.setMinimumHeight(dp(112));
        tile.setPadding(dp(14), dp(12), dp(14), dp(12));

        String st = court.getTrangThai();
        boolean isSelected = isCustomerMode && (court.getId() == selectedCourtId);
        if ("TRONG".equals(st)) {
            tile.setBackgroundResource(isSelected ? R.drawable.bg_court_free_sel : R.drawable.bg_court_free);
        } else if ("DA_DAT".equals(st)) {
            tile.setBackgroundResource(R.drawable.bg_court_booked);
        } else if ("DANG_CHOI".equals(st)) {
            tile.setBackgroundResource(R.drawable.bg_court_playing);
        } else {
            tile.setBackgroundResource(R.drawable.bg_court_maint);
        }

        if (isCustomerMode && "BAO_TRI".equals(st)) {
            tile.setAlpha(0.55f);
        } else if (isSelected && !"TRONG".equals(st)) {
            GradientDrawable selDrawable = new GradientDrawable();
            selDrawable.setCornerRadius(dp(22));
            selDrawable.setColor("DA_DAT".equals(st) ? Color.parseColor("#D97706") : Color.parseColor("#DC2626"));
            selDrawable.setStroke(dp(4), DataStore.isDarkMode ? Color.parseColor("#6EE7B7") : Color.parseColor("#064E3B"));
            tile.setBackground(selDrawable);
        }

        TextView wm = new TextView(this);
        FrameLayout.LayoutParams wmLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        wmLp.rightMargin = dp(-2);
        wmLp.bottomMargin = dp(-4);
        wm.setLayoutParams(wmLp);
        wm.setText("🏸");
        wm.setTextSize(34f);
        wm.setAlpha(0.25f);
        tile.addView(wm);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(court.getTenSan() + (isSelected ? " ✓" : ""));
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

        if (!isCustomerMode && "DANG_CHOI".equals(st)) {
            LichDatSan b = findPlayingBookingForCourt(court.getId());
            TextView tvTimer = new TextView(this);
            tvTimer.setPadding(0, dp(6), 0, 0);
            tvTimer.setTextColor(Color.WHITE);
            tvTimer.setTextSize(17f);
            tvTimer.setTypeface(null, Typeface.BOLD);
            registerTimerView(tvTimer, b != null ? b.getStartTimeMillis() : DataStore.startTimeSan3);
            content.addView(tvTimer);
        }

        tile.addView(content);
        tile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isCustomerMode) {
                    if ("BAO_TRI".equals(court.getTrangThai())) {
                        UiPopupHelper.showWarning(DaviesArenaActivity.this,
                                court.getTenSan() + " đang bảo trì",
                                "Sân hiện đang khóa bảo trì, vui lòng chọn sân khác.");
                    } else {
                        selectedCourtId = court.getId();
                        renderScreen();
                    }
                } else {
                    handleStaffCourtClick(court);
                }
            }
        });
        return tile;
    }

    public View buildReviewCardView(final DataStore.ReviewItem r, boolean showStaffHeader, View.OnClickListener onTap) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        if (r.stars <= 2) {
            bg.setColor(DataStore.isDarkMode ? Color.parseColor("#3A1D22") : Color.parseColor("#FEF2F2"));
            bg.setStroke(dp(2), Color.parseColor("#EF4444"));
        } else {
            bg.setColor(colCard());
            bg.setStroke(dp(1), Color.parseColor("#10B981"));
        }
        card.setBackground(bg);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.stars; i++) sb.append("★");
        String starBadge = sb.toString() + " (" + r.stars + ".0)";

        if (showStaffHeader) {
            LinearLayout top = createHorizontalRow();
            TextView tvSt = new TextView(this);
            tvSt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvSt.setText("🧑‍💼 " + r.staffName);
            tvSt.setTextColor(colInk());
            tvSt.setTextSize(15f);
            tvSt.setTypeface(null, Typeface.BOLD);
            top.addView(tvSt);

            TextView tvStars = createStatusPill(starBadge, r.stars <= 2 ? "DANG_CHOI" : "CHO_DUYET");
            top.addView(tvStars);
            card.addView(top);

            TextView tvWho = new TextView(this);
            tvWho.setText("👤 Khách hàng: " + r.customerName);
            tvWho.setTextColor(colMut());
            tvWho.setTextSize(12.5f);
            tvWho.setPadding(0, dp(3), 0, dp(2));
            card.addView(tvWho);
        } else {
            TextView tvTop = new TextView(this);
            tvTop.setText(starBadge + "  •  " + r.customerName);
            tvTop.setTextColor(r.stars <= 2 ? Color.parseColor("#EF4444") : colBig());
            tvTop.setTextSize(13f);
            tvTop.setTypeface(null, Typeface.BOLD);
            card.addView(tvTop);
        }

        TextView tvCmt = new TextView(this);
        tvCmt.setText("“" + r.comment + "”");
        tvCmt.setTextColor(colInk());
        tvCmt.setTextSize(14f);
        tvCmt.setLineSpacing(dp(3), 1f);
        tvCmt.setPadding(0, dp(4), 0, dp(4));
        card.addView(tvCmt);

        if (r.chips != null && r.chips.length > 0) {
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setPadding(0, dp(2), 0, dp(2));
            for (String ch : r.chips) {
                TextView c = createStatusPill("✓ " + ch, "DA_COC");
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = dp(6);
                c.setLayoutParams(clp);
                chipRow.addView(c);
            }
            card.addView(chipRow);
        }

        if (r.adminReply != null && !r.adminReply.isEmpty()) {
            card.addView(createMintNote("💬 Phản hồi của Chủ sân: " + r.adminReply));
        }

        if (r.stars <= 2 && showStaffHeader) {
            card.addView(createMintNote(r.resolved
                    ? "✅ Đã xử lý khiếu nại"
                    : "⚠️ Cần xử lý khiếu nại / Phản hồi khách (Chạm để mở)"));
        }

        if (onTap != null) {
            card.setOnClickListener(onTap);
        }
        return card;
    }

    public LinearLayout createSegmentedBar(String[] titles, int activeIdx, final OnSegmentSelectListener listener) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        bar.setLayoutParams(lp);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colCard());
        bg.setCornerRadius(dp(99));
        bg.setStroke(dp(1), colBorder());
        bar.setBackground(bg);

        for (int i = 0; i < titles.length; i++) {
            final int idx = i;
            boolean on = (i == activeIdx);
            TextView btn = new TextView(this);
            btn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
            btn.setGravity(Gravity.CENTER);
            btn.setText(titles[i]);
            btn.setTextSize(titles.length >= 3 ? 11.5f : 12.2f);
            btn.setTypeface(null, Typeface.BOLD);
            btn.setTextColor(on ? Color.WHITE : colMut());
            if (on) {
                btn.setBackgroundResource(R.drawable.bg_pill_teal);
            }
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onSelect(idx);
                }
            });
            bar.addView(btn);
        }
        return bar;
    }

    public LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colCard());
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), DataStore.isDarkMode ? Color.parseColor("#243B35") : Color.parseColor("#E4EFEC"));
        card.setBackground(bg);
        return card;
    }

    public LinearLayout createSoftMintBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        box.setLayoutParams(lp);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colMintBg());
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), colBorder());
        box.setBackground(bg);
        return box;
    }

    public LinearLayout createHorizontalRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    public TextView createSectionHeading(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(colInk());
        tv.setTextSize(16f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(4), dp(8), dp(4), dp(8));
        return tv;
    }

    public TextView createFieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(colMut());
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(8), 0, dp(4));
        return tv;
    }

    public TextView createSelectorBox(String text) {
        TextView tv = new TextView(this);
        tv.setPadding(dp(12), dp(11), dp(12), dp(11));
        tv.setText(text);
        tv.setTextColor(colInk());
        tv.setTextSize(14f);
        tv.setTypeface(null, Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colInputBg());
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), colBorder());
        tv.setBackground(bg);
        return tv;
    }

    public EditText createStyledEditText(String text, String hint) {
        EditText edt = new EditText(this);
        edt.setPadding(dp(12), dp(10), dp(12), dp(10));
        edt.setText(text);
        edt.setHint(hint);
        edt.setTextColor(colInk());
        edt.setHintTextColor(colMut());
        edt.setTextSize(14f);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colInputBg());
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), colBorder());
        edt.setBackground(bg);
        return edt;
    }

    public Spinner createStyledSpinner(ArrayList<String> items, int selectedIdx, AdapterView.OnItemSelectedListener listener) {
        Spinner sp = new Spinner(this);
        sp.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colInputBg());
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), colBorder());
        sp.setBackground(bg);

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, items) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                if (v instanceof TextView) ((TextView) v).setTextColor(colInk());
                return v;
            }
        };
        sp.setAdapter(adapter);
        if (selectedIdx >= 0 && selectedIdx < items.size()) sp.setSelection(selectedIdx, false);
        sp.setOnItemSelectedListener(listener);
        return sp;
    }

    public TextView createMintNote(String text) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        tv.setLayoutParams(lp);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        tv.setText(text);
        tv.setTextColor(colMut());
        tv.setTextSize(12.2f);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colMintBg());
        bg.setCornerRadius(dp(12));
        tv.setBackground(bg);
        return tv;
    }

    public LinearLayout createKeyValueRow(String key, String value, boolean highlightBig) {
        LinearLayout row = createHorizontalRow();
        row.setPadding(0, dp(4), 0, dp(4));

        TextView tvKey = new TextView(this);
        tvKey.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvKey.setText(key);
        tvKey.setTextColor(colInk());
        tvKey.setTextSize(13.5f);

        TextView tvVal = new TextView(this);
        tvVal.setText(value);
        tvVal.setTypeface(null, Typeface.BOLD);
        if (highlightBig) {
            tvVal.setTextColor(colBig());
            tvVal.setTextSize(19f);
        } else {
            tvVal.setTextColor(colInk());
            tvVal.setTextSize(13.8f);
        }
        row.addView(tvKey);
        row.addView(tvVal);
        return row;
    }

    public View createProgressBarView(int percent) {
        FrameLayout track = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        lp.topMargin = dp(5);
        lp.bottomMargin = dp(5);
        track.setLayoutParams(lp);

        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(Color.parseColor("#3394A3A2"));
        trackBg.setCornerRadius(dp(99));
        track.setBackground(trackBg);

        View fill = new View(this);
        if (percent <= 0) {
            return track;
        }
        final int wPct = Math.max(4, Math.min(100, percent));
        track.post(new Runnable() {
            @Override
            public void run() {
                int fullW = track.getWidth();
                ViewGroup.LayoutParams flp = fill.getLayoutParams();
                flp.width = Math.max(dp(8), fullW * wPct / 100);
                fill.setLayoutParams(flp);
            }
        });
        fill.setLayoutParams(new FrameLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.MATCH_PARENT));
        fill.setBackgroundResource(R.drawable.bg_pill_teal);
        track.addView(fill);
        return track;
    }

    public TextView createSelectableChip(String label, boolean active) {
        TextView tv = new TextView(this);
        tv.setPadding(dp(12), dp(7), dp(12), dp(7));
        tv.setText(label);
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        styleSelectableChip(tv, active);
        return tv;
    }

    public void styleSelectableChip(TextView tv, boolean active) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(99));
        if (active) {
            bg.setColor(Color.parseColor("#10B981"));
            bg.setStroke(dp(1), Color.parseColor("#10B981"));
            tv.setTextColor(Color.WHITE);
        } else {
            bg.setColor(colInputBg());
            bg.setStroke(dp(1), colBorder());
            tv.setTextColor(colInk());
        }
        tv.setBackground(bg);
    }

    public TextView createRoundCircleBtn(String symbol) {
        TextView tv = new TextView(this);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
        tv.setGravity(Gravity.CENTER);
        tv.setText(symbol);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(17f);
        tv.setTypeface(null, Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.parseColor("#10B981"));
        tv.setBackground(bg);
        return tv;
    }

    public CardView createProductThumbView(DichVuKho item, int sizeDp) {
        CardView cv = new CardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        lp.rightMargin = dp(10);
        cv.setLayoutParams(lp);
        cv.setRadius(dp(14));
        cv.setCardElevation(0f);

        ImageView iv = new ImageView(this);
        iv.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setImageResource(getServiceDrawableRes(item.getTenMon()));
        cv.addView(iv);
        return cv;
    }

    public AppCompatButton createPrimaryButton(String text) {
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

    public AppCompatButton createSmallButton(String text) {
        AppCompatButton btn = new AppCompatButton(this);
        btn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        btn.setPadding(dp(14), 0, dp(14), 0);
        btn.setBackgroundResource(R.drawable.bg_pill_teal);
        btn.setStateListAnimator(null);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(12.5f);
        btn.setTypeface(null, Typeface.BOLD);
        return btn;
    }

    public AppCompatButton createOutlineButton(String text) {
        AppCompatButton btn = new AppCompatButton(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(8);
        btn.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colCard());
        bg.setCornerRadius(dp(99));
        bg.setStroke(dp(1), Color.parseColor("#10B981"));
        btn.setBackground(bg);
        btn.setStateListAnimator(null);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextColor(colBig());
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        return btn;
    }

    public AppCompatButton createRedButton(String text) {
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

    public AppCompatButton createAmberButton(String text) {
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

    public TextView createStatusPill(String label, String status) {
        TextView tv = new TextView(this);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setText(label);
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(99));
        if ("TRONG".equals(status) || "DA_COC".equals(status)) {
            bg.setColor(Color.parseColor("#D1FAE5"));
            tv.setTextColor(Color.parseColor("#065F46"));
        } else if ("CHO_DUYET".equals(status) || "DA_DAT".equals(status)) {
            bg.setColor(Color.parseColor("#FEF3C7"));
            tv.setTextColor(Color.parseColor("#92400E"));
        } else if ("DANG_CHOI".equals(status)) {
            bg.setColor(Color.parseColor("#FEE2E2"));
            tv.setTextColor(Color.parseColor("#991B1B"));
        } else if ("HOAN_THANH".equals(status)) {
            bg.setColor(Color.parseColor("#E0E7FF"));
            tv.setTextColor(Color.parseColor("#3730A3"));
        } else {
            bg.setColor(Color.parseColor("#E5E7EB"));
            tv.setTextColor(Color.parseColor("#4B5563"));
        }
        tv.setBackground(bg);
        return tv;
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

    public LinearLayout createModalRoot(String titleText) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(22));

        TextView tv = new TextView(this);
        tv.setText(titleText);
        tv.setTextColor(colInk());
        tv.setTextSize(19f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        content.addView(tv);
        return content;
    }

    public AlertDialog createBottomModal(LinearLayout modalRoot) {
        ScrollView sv = new ScrollView(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colCard());
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), colBorder());
        sv.setBackground(bg);
        sv.addView(modalRoot);

        AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        return dlg;
    }

    public int countPendingDeposits() {
        int c = 0;
        for (LichDatSan b : DataStore.listLichDat) {
            if ("CHO_DUYET".equals(b.getTrangThai())) c++;
        }
        return c;
    }

    public String getCourtStatusLabel(String st) {
        if ("TRONG".equals(st)) return "TRỐNG";
        if ("DA_DAT".equals(st)) return "ĐÃ ĐẶT CỌC 30%";
        if ("DANG_CHOI".equals(st)) return "ĐANG CHƠI";
        return "BẢO TRÌ";
    }

    public String getBookingStatusLabel(String st) {
        if ("CHO_DUYET".equals(st)) return "Chờ xác nhận cọc";
        if ("DA_COC".equals(st)) return "Đã cọc 30%";
        if ("DANG_CHOI".equals(st)) return "Đang chơi";
        if ("HOAN_THANH".equals(st)) return "Hoàn thành (Đã Check-out)";
        if ("MAT_COC".equals(st)) return "Đã hủy (mất cọc)";
        return "Đã hủy (hoàn cọc)";
    }

    public int getServiceDrawableRes(String name) {
        String lower = name.toLowerCase(Locale.US);
        if (lower.contains("suối") || lower.contains("aquafina") || lower.contains("trà") || lower.contains("nước")) {
            if (lower.contains("revive") || lower.contains("chanh")) return R.drawable.img_item_revive;
            return R.drawable.img_item_water;
        } else if (lower.contains("revive") || lower.contains("chanh")) {
            return R.drawable.img_item_revive;
        } else if (lower.contains("cầu")) {
            return R.drawable.img_item_shuttlecock;
        } else {
            return R.drawable.img_item_racket;
        }
    }

    public String formatMoney(int amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.') + "đ";
    }

    public int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
