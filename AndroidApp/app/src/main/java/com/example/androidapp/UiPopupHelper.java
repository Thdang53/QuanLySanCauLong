package com.example.androidapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatButton;

import com.example.androidapp.model.DataStore;

/**
 * Hệ thống Popup thông báo ngữ cảnh chuẩn mẫu Davies Arena (#pp):
 * Có vòng tròn icon nổi tràn viền trên (-36dp), pill nhãn trạng thái, tiêu đề, bảng thông tin chi tiết và nút hành động,
 * đồng thời hỗ trợ cả chế độ Sáng (Light) và Tối (Dark).
 */
public class UiPopupHelper {

    public static final int TYPE_SUCCESS = 1;
    public static final int TYPE_WARNING = 2;
    public static final int TYPE_ERROR = 3;
    public static final int TYPE_INFO = 4;

    public static void showSuccess(Context context, String title, String message) {
        showContextualPopup(context, TYPE_SUCCESS, "✓", "THÀNH CÔNG", title, message, null, "Đã hiểu", 0, null);
    }

    public static void showSuccessWithIcon(Context context, String icon, String badgeText, String title, String message) {
        showContextualPopup(context, TYPE_SUCCESS, icon, badgeText, title, message, null, "Hoàn tất", 0, null);
    }

    public static void showSuccessWithAction(Context context, String icon, String badgeText,
                                             String title, String message, String buttonText,
                                             int autoDismissMs, Runnable onDone) {
        showContextualPopup(context, TYPE_SUCCESS, icon, badgeText, title, message, null, buttonText, autoDismissMs, onDone);
    }

    public static void showWarning(Context context, String title, String message) {
        showContextualPopup(context, TYPE_WARNING, "!", "CẢNH BÁO", title, message, null, "Đã hiểu", 0, null);
    }

    public static void showWarningWithIcon(Context context, String icon, String badgeText, String title, String message) {
        showContextualPopup(context, TYPE_WARNING, icon, badgeText, title, message, null, "Đã hiểu", 0, null);
    }

    public static void showError(Context context, String title, String message) {
        showContextualPopup(context, TYPE_ERROR, "✕", "LỖI", title, message, null, "Kiểm tra lại", 0, null);
    }

    public static void showInfo(Context context, String icon, String badgeText, String title, String message) {
        showContextualPopup(context, TYPE_INFO, icon, badgeText, title, message, null, "Đóng", 0, null);
    }

    /**
     * Hiển thị Popup có bảng dòng Key-Value giống hệt hàm popup(type, title, rows, btn, cb) trong mẫu HTML
     */
    public static void showRows(Context context, int type, String title, String[][] rows, String btnText, Runnable onDone) {
        String icon = (type == TYPE_SUCCESS) ? "✓" : (type == TYPE_WARNING ? "!" : (type == TYPE_ERROR ? "✕" : "i"));
        String badge = (type == TYPE_SUCCESS) ? "THÀNH CÔNG" : (type == TYPE_WARNING ? "CẢNH BÁO" : (type == TYPE_ERROR ? "LỖI" : "THÔNG TIN"));
        showContextualPopup(context, type, icon, badge, title, null, rows, btnText != null ? btnText : "Đóng", 0, onDone);
    }

    public static void showContextualPopup(final Context context, int type, String iconText,
                                           String badgeLabel, String title, String message,
                                           String[][] rows, String buttonText,
                                           int autoDismissMs, final Runnable onDone) {
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            if (act.isFinishing() || act.isDestroyed()) {
                if (onDone != null) onDone.run();
                return;
            }
        }

        boolean dark = DataStore.isDarkMode && (context instanceof DaviesArenaActivity);
        int cardColor = dark ? Color.parseColor("#16241F") : Color.WHITE;
        int titleColor = dark ? Color.parseColor("#E6F2EF") : Color.parseColor("#111827");
        int textColor = dark ? Color.parseColor("#B7CCC6") : Color.parseColor("#374151");
        int keyColor = dark ? Color.parseColor("#9DB5AF") : Color.parseColor("#4B5563");

        int primaryColor;
        int tagBgColor;
        int softBoxBgColor;
        int softBoxStrokeColor;

        if (type == TYPE_SUCCESS) {
            primaryColor = Color.parseColor("#10B981");
            tagBgColor = dark ? Color.parseColor("#0F382B") : Color.parseColor("#D1FAE5");
            softBoxBgColor = dark ? Color.parseColor("#12302A") : Color.parseColor("#F0FDF9");
            softBoxStrokeColor = dark ? Color.parseColor("#1F5145") : Color.parseColor("#A7F3D0");
        } else if (type == TYPE_WARNING) {
            primaryColor = Color.parseColor("#F59E0B");
            tagBgColor = dark ? Color.parseColor("#3D2E10") : Color.parseColor("#FEF3C7");
            softBoxBgColor = dark ? Color.parseColor("#2E2412") : Color.parseColor("#FFFBEB");
            softBoxStrokeColor = dark ? Color.parseColor("#6B4F1B") : Color.parseColor("#FDE68A");
        } else if (type == TYPE_ERROR) {
            primaryColor = Color.parseColor("#EF4444");
            tagBgColor = dark ? Color.parseColor("#3A1D22") : Color.parseColor("#FEE2E2");
            softBoxBgColor = dark ? Color.parseColor("#3A1D22") : Color.parseColor("#FEF2F2");
            softBoxStrokeColor = dark ? Color.parseColor("#7F1D1D") : Color.parseColor("#FECACA");
        } else {
            primaryColor = Color.parseColor("#0D9488");
            tagBgColor = dark ? Color.parseColor("#113432") : Color.parseColor("#CCFBF1");
            softBoxBgColor = dark ? Color.parseColor("#12302A") : Color.parseColor("#F0FDF9");
            softBoxStrokeColor = dark ? Color.parseColor("#1E4E4A") : Color.parseColor("#99F6E4");
        }

        FrameLayout outerWrap = new FrameLayout(context);
        outerWrap.setClipChildren(false);
        outerWrap.setClipToPadding(false);
        outerWrap.setPadding(dp(context, 18), dp(context, 42), dp(context, 18), dp(context, 16));

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(context, 20), dp(context, 46), dp(context, 20), dp(context, 20));

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(cardColor);
        cardBg.setCornerRadius(dp(context, 28));
        cardBg.setStroke(dp(context, 1), softBoxStrokeColor);
        card.setBackground(cardBg);

        // Nhãn trạng thái (.pk)
        if (badgeLabel != null && !badgeLabel.isEmpty()) {
            TextView tvTag = new TextView(context);
            LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tagLp.bottomMargin = dp(context, 8);
            tvTag.setLayoutParams(tagLp);
            tvTag.setPadding(dp(context, 12), dp(context, 4), dp(context, 12), dp(context, 4));
            tvTag.setText(badgeLabel);
            tvTag.setTextColor(primaryColor);
            tvTag.setTextSize(11f);
            tvTag.setTypeface(null, Typeface.BOLD);

            GradientDrawable tagBg = new GradientDrawable();
            tagBg.setColor(tagBgColor);
            tagBg.setCornerRadius(dp(context, 50));
            tvTag.setBackground(tagBg);
            card.addView(tvTag);
        }

        // Tiêu đề chính
        TextView tvTitle = new TextView(context);
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setText(title);
        tvTitle.setTextColor(titleColor);
        tvTitle.setTextSize(18.5f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setPadding(0, 0, 0, dp(context, 10));
        card.addView(tvTitle);

        // Khung chi tiết (bảng rows hoặc đoạn message)
        if ((rows != null && rows.length > 0) || (message != null && !message.isEmpty())) {
            LinearLayout msgBox = new LinearLayout(context);
            msgBox.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            boxLp.bottomMargin = dp(context, 16);
            msgBox.setLayoutParams(boxLp);
            msgBox.setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10));

            GradientDrawable boxBg = new GradientDrawable();
            boxBg.setColor(softBoxBgColor);
            boxBg.setCornerRadius(dp(context, 14));
            boxBg.setStroke(dp(context, 1), softBoxStrokeColor);
            msgBox.setBackground(boxBg);

            if (rows != null && rows.length > 0) {
                for (String[] r : rows) {
                    if (r == null || r.length < 2) continue;
                    LinearLayout rowView = new LinearLayout(context);
                    rowView.setOrientation(LinearLayout.HORIZONTAL);
                    rowView.setGravity(Gravity.CENTER_VERTICAL);
                    rowView.setPadding(0, dp(context, 4), 0, dp(context, 4));

                    TextView tvK = new TextView(context);
                    tvK.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
                    tvK.setText(r[0]);
                    tvK.setTextColor(keyColor);
                    tvK.setTextSize(12.8f);

                    TextView tvV = new TextView(context);
                    tvV.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
                    tvV.setGravity(Gravity.END);
                    tvV.setText(r[1]);
                    tvV.setTextColor(titleColor);
                    tvV.setTextSize(13.2f);
                    tvV.setTypeface(null, Typeface.BOLD);

                    rowView.addView(tvK);
                    rowView.addView(tvV);
                    msgBox.addView(rowView);
                }
            }

            if (message != null && !message.isEmpty()) {
                TextView tvMessage = new TextView(context);
                tvMessage.setGravity(Gravity.CENTER);
                tvMessage.setText(message);
                tvMessage.setTextColor(textColor);
                tvMessage.setTextSize(13.5f);
                tvMessage.setLineSpacing(dp(context, 3), 1.0f);
                msgBox.addView(tvMessage);
            }

            card.addView(msgBox);
        }

        final AlertDialog dlg = new AlertDialog.Builder(context)
                .setView(outerWrap)
                .setCancelable(onDone == null)
                .create();

        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        final boolean[] completed = {false};
        final Runnable finishAction = new Runnable() {
            @Override
            public void run() {
                if (completed[0]) return;
                completed[0] = true;
                try {
                    if (dlg.isShowing()) dlg.dismiss();
                } catch (Exception ignored) {}
                if (onDone != null) onDone.run();
            }
        };

        // Nút hành động bo tròn theo màu ngữ cảnh
        AppCompatButton btnAction = new AppCompatButton(context);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 46));
        btnAction.setLayoutParams(btnLp);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(primaryColor);
        btnBg.setCornerRadius(dp(context, 99));
        btnAction.setBackground(btnBg);
        btnAction.setStateListAnimator(null);
        btnAction.setAllCaps(false);
        btnAction.setText(buttonText != null ? buttonText : "Đóng");
        btnAction.setTextColor(Color.WHITE);
        btnAction.setTextSize(14.5f);
        btnAction.setTypeface(null, Typeface.BOLD);
        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishAction.run();
            }
        });
        card.addView(btnAction);

        outerWrap.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Vòng tròn icon nổi tràn viền trên (.pic: 72dp, marginTop = -36dp)
        TextView tvIconBadge = new TextView(context);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(context, 72), dp(context, 72));
        iconLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        iconLp.topMargin = dp(context, -36);
        tvIconBadge.setLayoutParams(iconLp);
        tvIconBadge.setGravity(Gravity.CENTER);
        tvIconBadge.setText(iconText);
        tvIconBadge.setTextColor(Color.WHITE);
        tvIconBadge.setTextSize(26f);
        tvIconBadge.setTypeface(null, Typeface.BOLD);
        tvIconBadge.setElevation(dp(context, 6));

        GradientDrawable circleBg = new GradientDrawable();
        circleBg.setShape(GradientDrawable.OVAL);
        circleBg.setColor(primaryColor);
        circleBg.setStroke(dp(context, 5), cardColor);
        tvIconBadge.setBackground(circleBg);
        outerWrap.addView(tvIconBadge);

        dlg.show();

        if (autoDismissMs > 0) {
            new Handler(Looper.getMainLooper()).postDelayed(finishAction, autoDismissMs);
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
