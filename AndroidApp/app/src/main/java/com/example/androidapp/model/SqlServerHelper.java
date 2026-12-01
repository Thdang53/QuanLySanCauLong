package com.example.androidapp.model;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Kết nối từ Android (tự động nhận diện Máy ảo Emulator -> 10.0.2.2:8080 hoặc Điện thoại thật qua USB adb reverse -> 127.0.0.1:8080)
 * tới Backend Server & Microsoft SQL Server (BadmintonDB).
 */
public class SqlServerHelper {

    private static final String ROOT_URL = resolveRootUrl();
    private static final String BASE_URL = ROOT_URL + "/auth";
    private static final String ADMIN_URL = ROOT_URL + "/admin";

    private static String resolveRootUrl() {
        String fp = Build.FINGERPRINT != null ? Build.FINGERPRINT.toLowerCase() : "";
        String model = Build.MODEL != null ? Build.MODEL.toLowerCase() : "";
        String product = Build.PRODUCT != null ? Build.PRODUCT.toLowerCase() : "";
        String brand = Build.BRAND != null ? Build.BRAND.toLowerCase() : "";
        String hardware = Build.HARDWARE != null ? Build.HARDWARE.toLowerCase() : "";
        boolean isEmulator = fp.startsWith("generic")
                || fp.contains("emulator")
                || model.contains("emulator")
                || model.contains("android sdk built for")
                || product.contains("sdk")
                || product.contains("emulator")
                || hardware.contains("ranchu")
                || hardware.contains("goldfish")
                || (brand.startsWith("generic") && Build.DEVICE != null && Build.DEVICE.toLowerCase().startsWith("generic"));
        return isEmulator ? "http://10.0.2.2:8080/api" : "http://127.0.0.1:8080/api";
    }
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static class UserAccount {
        public final int id;
        public final String username;
        public final String phone;
        public final String fullName;
        public final String role;

        public UserAccount(int id, String username, String phone, String fullName, String role) {
            this.id = id;
            this.username = username;
            this.phone = phone;
            this.fullName = fullName;
            this.role = role;
        }
    }

    public interface AuthCallback {
        void onSuccess(UserAccount account);
        void onError(String message);
    }

    public interface RegisterCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    public interface BookingIdCallback {
        void onCreated(int sqlBookingId);
    }

    public interface SyncCallback {
        void onSynced(boolean success);
    }

    public void authenticateAsync(final String userOrPhone, final String password, final AuthCallback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                Exception lastEx = null;
                for (int attempt = 1; attempt <= 2; attempt++) {
                    HttpURLConnection conn = null;
                    try {
                        String q = "user=" + URLEncoder.encode(userOrPhone.trim(), "UTF-8")
                                + "&pass=" + URLEncoder.encode(password.trim(), "UTF-8");
                        URL url = new URL(BASE_URL + "/login?" + q);
                        conn = (HttpURLConnection) url.openConnection();
                        conn.setRequestMethod("GET");
                        conn.setUseCaches(false);
                        conn.setRequestProperty("Connection", "close");
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(10000);

                        int code = conn.getResponseCode();
                        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                        final String resp = reader.readLine();
                        reader.close();

                        if (resp != null && resp.startsWith("OK|")) {
                            String[] parts = resp.split("\\|");
                            int id = Integer.parseInt(parts[1].trim());
                            String username = parts[2].trim();
                            String phone = parts[3].trim();
                            String fullName = normalizeDisplayName(username, parts[4].trim());
                            String role = parts[5].trim();
                            final UserAccount acc = new UserAccount(id, username, phone, fullName, role);
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    callback.onSuccess(acc);
                                }
                            });
                            return;
                        } else if (code == 401) {
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    callback.onError("Sai tài khoản hoặc mật khẩu trong SQL Server!");
                                }
                            });
                            return;
                        }
                    } catch (final Exception e) {
                        lastEx = e;
                    } finally {
                        if (conn != null) {
                            conn.disconnect();
                        }
                    }
                }
                final String errMsg = (lastEx != null) ? lastEx.getMessage() : "Không nhận được phản hồi";
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onError("Lỗi kết nối SQL Server Backend (port 8080): " + errMsg);
                    }
                });
            }
        });
    }

    private String normalizeDisplayName(String username, String rawName) {
        if ("khach".equalsIgnoreCase(username)) return "Nguyễn Minh Khang";
        if ("hungnv".equalsIgnoreCase(username) || "nhanvien".equalsIgnoreCase(username)) return "Nguyễn Văn Hùng";
        if ("maitran".equalsIgnoreCase(username)) return "Trần Thị Mai";
        if ("namle".equalsIgnoreCase(username)) return "Lê Hoàng Nam";
        if ("quanly".equalsIgnoreCase(username)) return "Chủ sân / Quản lý";
        if ("tuanle".equalsIgnoreCase(username)) return "Lê Tuấn Kiệt";
        if ("baotran".equalsIgnoreCase(username)) return "Trần Quốc Bảo";
        return rawName;
    }

    public void registerCustomerAsync(final String username, final String phone, final String fullName,
                                      final String password, final RegisterCallback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String q = "user=" + URLEncoder.encode(username.trim(), "UTF-8")
                            + "&phone=" + URLEncoder.encode(phone.trim(), "UTF-8")
                            + "&name=" + URLEncoder.encode(fullName.trim(), "UTF-8")
                            + "&pass=" + URLEncoder.encode(password.trim(), "UTF-8");
                    URL url = new URL(BASE_URL + "/register?" + q);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setUseCaches(false);
                    conn.setRequestProperty("Connection", "close");
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(10000);

                    int code = conn.getResponseCode();
                    InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                    BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                    final String resp = reader.readLine();
                    reader.close();

                    if (resp != null && resp.startsWith("OK|")) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                callback.onSuccess("Đã lưu tài khoản vào SQL Server (BadmintonDB) thành công!");
                            }
                        });
                    } else {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                callback.onError("Tài khoản hoặc SĐT đã tồn tại trong SQL Server!");
                            }
                        });
                    }
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError("Lỗi kết nối SQL Server Backend: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private void fireGetAsync(final String fullUrl) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    URL url = new URL(fullUrl);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(3000);
                    conn.setReadTimeout(3000);
                    conn.getResponseCode();
                    conn.disconnect();
                } catch (Exception ignored) {}
            }
        });
    }

    private String enc(String val) {
        try {
            return URLEncoder.encode(val == null ? "" : val, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public void updateCourtAsync(int id, int price, String status) {
        fireGetAsync(ADMIN_URL + "/update-court?id=" + id + "&price=" + price + "&status=" + enc(status));
    }

    public void addCourtAsync(String name, int price) {
        fireGetAsync(ADMIN_URL + "/add-court?name=" + enc(name) + "&price=" + price);
    }

    public void updateServiceAsync(int id, int price, int stock) {
        fireGetAsync(ADMIN_URL + "/update-service?id=" + id + "&price=" + price + "&stock=" + stock);
    }

    public void addServiceAsync(String name, int price, String unit, int stock) {
        addServiceWithCategoryAsync(name, price, unit, stock, "drink");
    }

    public void addServiceWithCategoryAsync(String name, int price, String unit, int stock, String cat) {
        fireGetAsync(ADMIN_URL + "/add-service?name=" + enc(name) + "&price=" + price
                + "&unit=" + enc(unit) + "&stock=" + stock + "&cat=" + enc(cat));
    }

    public void createBookingAsync(int courtId, String dateIso, int from, int to, String slot,
                                   int fee, int dep, String status, boolean walkin,
                                   String custName, String phone, int prepaid, String seriesId) {
        createBookingAsync(courtId, dateIso, from, to, slot, fee, dep, status, walkin,
                custName, phone, prepaid, seriesId, null);
    }

    public void createBookingAsync(int courtId, String dateIso, int from, int to, String slot,
                                   int fee, int dep, String status, boolean walkin,
                                   String custName, String phone, int prepaid, String seriesId,
                                   final BookingIdCallback callback) {
        final String fullUrl = ROOT_URL + "/booking/create?court=" + courtId
                + "&date=" + enc(dateIso) + "&from=" + from + "&to=" + to
                + "&slot=" + enc(slot) + "&fee=" + fee + "&dep=" + dep
                + "&status=" + enc(status) + "&walkin=" + (walkin ? 1 : 0)
                + "&name=" + enc(custName) + "&phone=" + enc(phone)
                + "&prepaid=" + prepaid + "&series=" + enc(seriesId);
        executor.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(fullUrl);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setUseCaches(false);
                    conn.setRequestProperty("Connection", "close");
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(8000);
                    int code = conn.getResponseCode();
                    InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                    if (is != null) {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                        String line = reader.readLine();
                        reader.close();
                        if (callback != null && line != null && line.startsWith("OK|")) {
                            final int newId = Integer.parseInt(line.substring(3).trim());
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    callback.onCreated(newId);
                                }
                            });
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        });
    }

    public void updateBookingStatusAsync(int id, String status, int extraMin, int fee,
                                         int courtId, String dateIso, int fromHour) {
        StringBuilder url = new StringBuilder(ROOT_URL + "/booking/update?id=" + id);
        if (status != null && !status.isEmpty()) url.append("&status=").append(enc(status));
        if (extraMin >= 0) url.append("&extraMin=").append(extraMin);
        if (fee >= 0) url.append("&fee=").append(fee);
        if (courtId > 0) url.append("&court=").append(courtId);
        if (dateIso != null && !dateIso.isEmpty()) url.append("&date=").append(enc(dateIso));
        if (fromHour >= 0) url.append("&from=").append(fromHour);
        fireGetAsync(url.toString());
    }

    public void saveVoucherAsync(String code, int pct, String desc, Integer fromH, Integer toH, boolean active) {
        StringBuilder url = new StringBuilder(ROOT_URL + "/voucher/save?code=" + enc(code)
                + "&pct=" + pct + "&desc=" + enc(desc) + "&active=" + (active ? 1 : 0));
        if (fromH != null && toH != null) {
            url.append("&from=").append(fromH).append("&to=").append(toH);
        }
        fireGetAsync(url.toString());
    }

    public void syncAllFromServerAsync(final SyncCallback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                boolean ok = false;
                final List<String> lines = new ArrayList<>();
                try {
                    URL url = new URL(ROOT_URL + "/sync/state");
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setUseCaches(false);
                    conn.setRequestProperty("Connection", "close");
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(10000);
                    int code = conn.getResponseCode();
                    if (code >= 200 && code < 300) {
                        BufferedReader reader = new BufferedReader(
                                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                        String ln;
                        while ((ln = reader.readLine()) != null) {
                            ln = ln.trim();
                            if (!ln.isEmpty()) lines.add(ln);
                        }
                        reader.close();
                        ok = !lines.isEmpty() && "OK|SYNC".equals(lines.get(0));
                    }
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }

                final boolean finalOk = ok;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (finalOk) {
                            DataStore.applyServerSyncLines(lines);
                        }
                        if (callback != null) {
                            callback.onSynced(finalOk);
                        }
                    }
                });
            }
        });
    }

    public void createInvoiceAsync(String code, String dateIso, String courtName, int fee, int svc,
                                   int coc, int counter, boolean walkin, String custName,
                                   String phone, int vipAdd) {
        fireGetAsync(ROOT_URL + "/invoice/create?code=" + enc(code) + "&date=" + enc(dateIso)
                + "&court=" + enc(courtName) + "&fee=" + fee + "&svc=" + svc
                + "&coc=" + coc + "&counter=" + counter + "&walkin=" + (walkin ? 1 : 0)
                + "&cust=" + enc(custName) + "&phone=" + enc(phone) + "&vipAdd=" + vipAdd);
    }

    public void logAuditAsync(String time, String who, String role, String action, String detail) {
        fireGetAsync(ROOT_URL + "/audit/log?time=" + enc(time) + "&who=" + enc(who)
                + "&role=" + enc(role) + "&action=" + enc(action) + "&detail=" + enc(detail));
    }
}
