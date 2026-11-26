package com.example.androidapp.model;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;

import androidx.core.app.NotificationCompat;

import com.example.androidapp.R;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Tiện ích Xuất Báo cáo thực tế trên Android:
 * 1. Xuất file Excel CSV chuẩn UTF-8 BOM (mở tiếng Việt không lỗi font trên Microsoft Excel) + Sao chép Clipboard
 * 2. Xuất file PDF báo cáo quản trị thật qua Android PrintManager / PdfDocument
 * 3. Đẩy thông báo hệ thống thật lên thanh trạng thái điện thoại (Android System Notification)
 */
public class ReportExportHelper {

    private static final String CHANNEL_ID = "davies_arena_channel";
    private static int notifSeq = 2000;

    public static String buildInvoicesCsvContent() {
        StringBuilder sb = new StringBuilder();
        sb.append("Mã HĐ,Ngày,Sân,Từ giờ,Đến giờ,Loại khách,Khách hàng,SĐT,Thu ngân,Cọc VietQR,Thu tại quầy,Dịch vụ,Tổng cộng\n");
        for (DataStore.HoaDonChiTiet x : DataStore.listTatCaHoaDon) {
            sb.append(csvSafe(x.maHoaDon)).append(',')
                    .append(csvSafe(x.ngayIso)).append(',')
                    .append(csvSafe(x.tenSan)).append(',')
                    .append(String.format(Locale.US, "%02d:00", x.gioTu)).append(',')
                    .append(String.format(Locale.US, "%02d:00", x.gioDen)).append(',')
                    .append(x.walkin ? "Khách vãng lai" : "Đặt trước").append(',')
                    .append(csvSafe(x.tenKhach)).append(',')
                    .append(csvSafe(x.sdtKhach)).append(',')
                    .append(csvSafe(x.nhanVienThu)).append(',')
                    .append(x.tienCocQR).append(',')
                    .append(x.tienThuTaiQuay).append(',')
                    .append(x.tienDichVu).append(',')
                    .append(x.getTongThu()).append('\n');
        }
        return sb.toString();
    }

    public static File saveCsvToAppFiles(Context context, String csvText) {
        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null) dir = context.getFilesDir();
            File outFile = new File(dir, "DaviesArena_BaoCao_" + DataStore.getRealTodayIso() + ".csv");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                // Ghi UTF-8 BOM để Microsoft Excel đọc tiếng Việt chuẩn 100%
                fos.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
                fos.write(csvText.getBytes(StandardCharsets.UTF_8));
            }
            return outFile;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean copyToClipboard(Context context, String label, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, text));
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static void printRevenuePdfReport(final Activity activity) {
        try {
            PrintManager pm = (PrintManager) activity.getSystemService(Context.PRINT_SERVICE);
            if (pm == null) return;
            String jobName = "DaviesArena_BaoCao_" + DataStore.getRealTodayIso();
            pm.print(jobName, new PrintDocumentAdapter() {
                private PrintAttributes attrs;

                @Override
                public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                     CancellationSignal cancellationSignal,
                                     LayoutResultCallback callback, Bundle extras) {
                    this.attrs = newAttributes;
                    if (cancellationSignal.isCanceled()) {
                        callback.onLayoutCancelled();
                        return;
                    }
                    PrintDocumentInfo info = new PrintDocumentInfo.Builder(jobName + ".pdf")
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .setPageCount(1)
                            .build();
                    callback.onLayoutFinished(info, true);
                }

                @Override
                public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                    CancellationSignal cancellationSignal,
                                    WriteResultCallback callback) {
                    PdfDocument pdf = new PdfDocument();
                    try {
                        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
                        PdfDocument.Page page = pdf.startPage(pageInfo);
                        Canvas c = page.getCanvas();

                        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
                        titleP.setColor(Color.parseColor("#064E3B"));
                        titleP.setTextSize(18f);
                        titleP.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

                        Paint subP = new Paint(Paint.ANTI_ALIAS_FLAG);
                        subP.setColor(Color.parseColor("#374151"));
                        subP.setTextSize(11f);

                        Paint boldP = new Paint(Paint.ANTI_ALIAS_FLAG);
                        boldP.setColor(Color.parseColor("#111827"));
                        boldP.setTextSize(11f);
                        boldP.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

                        int y = 46;
                        c.drawText("BÁO CÁO DOANH THU & VẬN HÀNH - DAVIES ARENA", 36, y, titleP);
                        y += 20;
                        c.drawText("Ngày xuất báo cáo: " + DataStore.nowFullStr(), 36, y, subP);
                        y += 24;

                        long totalAll = 0;
                        int walkCount = 0;
                        for (DataStore.HoaDonChiTiet hd : DataStore.listTatCaHoaDon) {
                            totalAll += hd.getTongThu();
                            if (hd.walkin) walkCount++;
                        }
                        c.drawText("Tổng số hóa đơn: " + DataStore.listTatCaHoaDon.size()
                                + "  |  Đơn khách vãng lai: " + walkCount
                                + "  |  Tổng thu lũy kế: " + formatVnd((int) totalAll), 36, y, boldP);
                        y += 24;

                        c.drawText("Mã HĐ      Ngày         Sân      Giờ chơi     Khách hàng             Tổng thu", 36, y, boldP);
                        y += 16;

                        int maxRows = Math.min(34, DataStore.listTatCaHoaDon.size());
                        for (int i = 0; i < maxRows; i++) {
                            DataStore.HoaDonChiTiet hd = DataStore.listTatCaHoaDon.get(i);
                            String line = String.format(Locale.US, "%-9s  %-11s  %-7s  %02d:00-%02d:00  %-20s  %s",
                                    hd.maHoaDon, hd.ngayIso, hd.tenSan, hd.gioTu, hd.gioDen,
                                    truncate(hd.tenKhach + (hd.walkin ? " (VL)" : ""), 20),
                                    formatVnd(hd.getTongThu()));
                            c.drawText(line, 36, y, subP);
                            y += 16;
                        }

                        pdf.finishPage(page);
                        try (FileOutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                            pdf.writeTo(out);
                        }
                        callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                    } catch (Exception e) {
                        callback.onWriteFailed(e.getMessage());
                    } finally {
                        pdf.close();
                    }
                }
            }, null);
        } catch (Exception ignored) {}
    }

    public static void postSystemNotification(Context context, String title, String body) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "Thông báo Davies Arena", NotificationManager.IMPORTANCE_DEFAULT);
                nm.createNotificationChannel(ch);
            }
            NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT);
            nm.notify(notifSeq++, b.build());
        } catch (Exception ignored) {}
    }

    private static String csvSafe(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static String truncate(String s, int len) {
        if (s == null) return "";
        return s.length() <= len ? s : s.substring(0, len - 1) + "…";
    }

    private static String formatVnd(int amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.') + "đ";
    }
}
