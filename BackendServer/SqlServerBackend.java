import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Backend HTTP Server (Port 8080) kết nối trực tiếp Microsoft SQL Server (.\SQLEXPRESS hoặc .\SQL2025 -> BadmintonDB).
 * Đồng bộ thực tế cả 3 vai trò (Khách hàng, Nhân viên trực quầy, Chủ sân) bao gồm Đặt sân, Khách vãng lai, Hóa đơn, VIP, Kho và Nhật ký.
 */
public class SqlServerBackend {

    private static String SQL_SERVER = detectSqlServerInstance();
    private static final String DB_NAME = "BadmintonDB";

    private static String detectSqlServerInstance() {
        String[] candidates = {".\\SQLEXPRESS", ".\\SQL2025", "localhost"};
        for (String candidate : candidates) {
            try {
                ProcessBuilder pb = new ProcessBuilder(
                        "sqlcmd", "-S", candidate, "-h", "-1", "-W", "-Q", "SET NOCOUNT ON; SELECT 1;"
                );
                pb.redirectErrorStream(true);
                Process p = pb.start();
                BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                String line;
                boolean ok = false;
                while ((line = reader.readLine()) != null) {
                    if ("1".equals(line.trim())) {
                        ok = true;
                        break;
                    }
                }
                p.waitFor();
                if (ok) return candidate;
            } catch (Exception ignored) {}
        }
        return ".\\SQLEXPRESS";
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", 8080), 0);

        // API 1: Đăng nhập
        server.createContext("/api/auth/login", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
                String user = escapeSql(params.getOrDefault("user", ""));
                String pass = escapeSql(params.getOrDefault("pass", ""));

                String sql = "SET NOCOUNT ON; SELECT TOP 1 CONCAT('OK|', MaNguoiDung, '|', TaiKhoan, '|', SoDienThoai, '|', HoTen, '|', VaiTro) "
                        + "FROM NGUOI_DUNG WHERE (TaiKhoan = N'" + user + "' OR SoDienThoai = N'" + user + "') AND MatKhau = N'" + pass + "';";

                String result = runSqlCmd(sql);
                if (result.startsWith("OK|")) {
                    sendResponse(exchange, 200, result);
                } else {
                    sendResponse(exchange, 401, "ERR|Invalid credentials");
                }
            }
        });

        // API 2: Đăng ký Khách hàng
        server.createContext("/api/auth/register", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
                String user = escapeSql(params.getOrDefault("user", ""));
                String phone = escapeSql(params.getOrDefault("phone", ""));
                String name = escapeSql(params.getOrDefault("name", ""));
                String pass = escapeSql(params.getOrDefault("pass", ""));

                if (user.isEmpty() || phone.isEmpty() || pass.isEmpty()) {
                    sendResponse(exchange, 400, "ERR|Missing fields");
                    return;
                }

                String checkSql = "SET NOCOUNT ON; SELECT COUNT(*) FROM NGUOI_DUNG WHERE TaiKhoan = N'" + user + "' OR SoDienThoai = N'" + phone + "';";
                String countStr = runSqlCmd(checkSql);
                if (!"0".equals(countStr)) {
                    sendResponse(exchange, 409, "ERR|Exists");
                    return;
                }

                String insertSql = "SET NOCOUNT ON; INSERT INTO NGUOI_DUNG (TaiKhoan, SoDienThoai, HoTen, MatKhau, VaiTro, DiemVIP) "
                        + "VALUES (N'" + user + "', N'" + phone + "', N'" + name + "', N'" + pass + "', N'CUSTOMER', 0); SELECT 'OK|Registered';";
                String insResult = runSqlCmd(insertSql);
                sendResponse(exchange, insResult.contains("OK|Registered") ? 200 : 500,
                        insResult.contains("OK|Registered") ? "OK|Registered" : "ERR|Insert failed");
            }
        });

        // API 3: Cập nhật sân
        server.createContext("/api/admin/update-court", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
                int id = parseIntSafe(params.getOrDefault("id", "0"), 0);
                int price = parseIntSafe(params.getOrDefault("price", "80000"), 80000);
                String status = escapeSql(params.getOrDefault("status", "TRONG"));

                if (id <= 0) {
                    sendResponse(exchange, 400, "ERR|Invalid court id");
                    return;
                }

                String sql = "SET NOCOUNT ON; UPDATE SAN_CAU_LONG SET GiaMoiGio = " + price
                        + ", TrangThai = N'" + status + "' WHERE MaSan = " + id + "; SELECT 'OK|UpdatedCourt';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|UpdatedCourt" : "ERR|UpdateFailed");
            }
        });

        // API 4: Thêm sân mới
        server.createContext("/api/admin/add-court", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
                String name = escapeSql(params.getOrDefault("name", "Sân mới"));
                int price = parseIntSafe(params.getOrDefault("price", "80000"), 80000);

                String sql = "SET NOCOUNT ON; INSERT INTO SAN_CAU_LONG (TenSan, MoTa, GiaMoiGio, TrangThai) "
                        + "VALUES (N'" + name + "', N'Sân tiêu chuẩn mới', " + price + ", N'TRONG'); SELECT 'OK|AddedCourt';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|AddedCourt" : "ERR|AddFailed");
            }
        });

        // API 5: Cập nhật mặt hàng kho
        server.createContext("/api/admin/update-service", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
                int id = parseIntSafe(params.getOrDefault("id", "0"), 0);
                int price = parseIntSafe(params.getOrDefault("price", "10000"), 10000);
                int stock = parseIntSafe(params.getOrDefault("stock", "0"), 0);

                if (id <= 0) {
                    sendResponse(exchange, 400, "ERR|Invalid service id");
                    return;
                }

                String sql = "SET NOCOUNT ON; UPDATE DICH_VU SET DonGia = " + price
                        + ", SoLuongTon = " + stock + " WHERE MaDV = " + id + "; SELECT 'OK|UpdatedService';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|UpdatedService" : "ERR|UpdateFailed");
            }
        });

        // API 6: Thêm mặt hàng kho
        server.createContext("/api/admin/add-service", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());
                String name = escapeSql(params.getOrDefault("name", "Mặt hàng mới"));
                int price = parseIntSafe(params.getOrDefault("price", "15000"), 15000);
                String unit = escapeSql(params.getOrDefault("unit", "Chai"));
                int stock = parseIntSafe(params.getOrDefault("stock", "20"), 20);
                String cat = escapeSql(params.getOrDefault("cat", "drink"));

                String sql = "SET NOCOUNT ON; INSERT INTO DICH_VU (TenDV, DonGia, DonViTinh, SoLuongTon, DanhMuc) "
                        + "VALUES (N'" + name + "', " + price + ", N'" + unit + "', " + stock + ", N'" + cat + "'); SELECT 'OK|AddedService';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|AddedService" : "ERR|AddFailed");
            }
        });

        // API 7: Tạo đơn đặt sân (Đặt trước hoặc Khách vãng lai)
        server.createContext("/api/booking/create", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> p = parseQuery(exchange.getRequestURI().getRawQuery());
                int courtId = parseIntSafe(p.getOrDefault("court", "1"), 1);
                String date = escapeSql(p.getOrDefault("date", ""));
                int from = parseIntSafe(p.getOrDefault("from", "18"), 18);
                int to = parseIntSafe(p.getOrDefault("to", "20"), 20);
                String slot = escapeSql(p.getOrDefault("slot", ""));
                int fee = parseIntSafe(p.getOrDefault("fee", "0"), 0);
                int dep = parseIntSafe(p.getOrDefault("dep", "0"), 0);
                String status = escapeSql(p.getOrDefault("status", "CHO_DUYET"));
                int walkin = parseIntSafe(p.getOrDefault("walkin", "0"), 0);
                String custName = escapeSql(p.getOrDefault("name", ""));
                String phone = escapeSql(p.getOrDefault("phone", ""));
                int prepaid = parseIntSafe(p.getOrDefault("prepaid", "0"), 0);
                String series = escapeSql(p.getOrDefault("series", ""));

                String sql = "SET NOCOUNT ON; INSERT INTO DAT_SAN (MaSan, MaNguoiDung, NgayChoi, GioBatDau, GioKetThuc, KhungGio, "
                        + "TienSanTamTinh, TienCoc30PhanTram, TrangThaiDatSan, MaChuoiCoDinh, LaKhachVangLai, TenKhachVangLai, SdtKhachVangLai, TienTraTruoc) "
                        + "VALUES (" + courtId + ", " + (walkin == 1 ? "NULL" : "1") + ", N'" + date + "', " + from + ", " + to
                        + ", N'" + slot + "', " + fee + ", " + dep + ", N'" + status + "', "
                        + (series.isEmpty() ? "NULL" : "N'" + series + "'") + ", " + walkin
                        + ", N'" + custName + "', N'" + phone + "', " + prepaid + "); SELECT 'OK|CreatedBooking';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|CreatedBooking" : "ERR|BookingFailed");
            }
        });

        // API 8: Lưu Hóa đơn Check-out & Cộng điểm VIP
        server.createContext("/api/invoice/create", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> p = parseQuery(exchange.getRequestURI().getRawQuery());
                String code = escapeSql(p.getOrDefault("code", "HD0099"));
                String date = escapeSql(p.getOrDefault("date", ""));
                String court = escapeSql(p.getOrDefault("court", "Sân 1"));
                int fee = parseIntSafe(p.getOrDefault("fee", "0"), 0);
                int svc = parseIntSafe(p.getOrDefault("svc", "0"), 0);
                int coc = parseIntSafe(p.getOrDefault("coc", "0"), 0);
                int counter = parseIntSafe(p.getOrDefault("counter", "0"), 0);
                int walkin = parseIntSafe(p.getOrDefault("walkin", "0"), 0);
                String cust = escapeSql(p.getOrDefault("cust", ""));
                String phone = escapeSql(p.getOrDefault("phone", ""));
                int vipAdd = parseIntSafe(p.getOrDefault("vipAdd", "0"), 0);

                String totalStr = String.valueOf(coc + counter + svc);
                String sql = "SET NOCOUNT ON; INSERT INTO HOA_DON (MaPhieu, NgayLap, TenSan, TienSanThucTe, TienDichVu, TienCocDaTru, TienThuTaiQuay, TongThanhToan, LaKhachVangLai, TenKhachHang, SdtKhachHang) "
                        + "VALUES (N'" + code + "', N'" + date + "', N'" + court + "', " + fee + ", " + svc + ", " + coc + ", " + counter + ", " + totalStr + ", " + walkin + ", N'" + cust + "', N'" + phone + "'); ";
                if (vipAdd > 0 && !phone.isEmpty()) {
                    sql += "UPDATE NGUOI_DUNG SET DiemVIP = DiemVIP + " + vipAdd + " WHERE SoDienThoai = N'" + phone + "'; ";
                }
                sql += "SELECT 'OK|CreatedInvoice';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|CreatedInvoice" : "ERR|InvoiceFailed");
            }
        });

        // API 9: Ghi Nhật ký thao tác vào SQL Server
        server.createContext("/api/audit/log", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> p = parseQuery(exchange.getRequestURI().getRawQuery());
                String time = escapeSql(p.getOrDefault("time", ""));
                String who = escapeSql(p.getOrDefault("who", ""));
                String role = escapeSql(p.getOrDefault("role", ""));
                String action = escapeSql(p.getOrDefault("action", ""));
                String detail = escapeSql(p.getOrDefault("detail", ""));

                String sql = "SET NOCOUNT ON; INSERT INTO NHAT_KY_HE_THONG (ThoiDiem, NguoiThucHien, VaiTro, HanhDong, ChiTiet) "
                        + "VALUES (N'" + time + "', N'" + who + "', N'" + role + "', N'" + action + "', N'" + detail + "'); SELECT 'OK|Logged';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|Logged" : "ERR|LogFailed");
            }
        });

        server.setExecutor(null);
        System.out.println("==================================================");
        System.out.println("SQL Server Backend is running at http://0.0.0.0:8080");
        System.out.println("Connected to: " + SQL_SERVER + " -> " + DB_NAME);
        System.out.println("==================================================");
        server.start();
    }

    private static String runSqlCmd(String query) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "sqlcmd", "-S", SQL_SERVER, "-d", DB_NAME, "-h", "-1", "-W", "-f", "i:65001,o:65001", "-Q", query
            );
            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String line;
            String firstLine = "";
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty() && firstLine.isEmpty()) {
                    firstLine = line;
                }
            }
            p.waitFor();
            return firstLine;
        } catch (Exception e) {
            return "ERR|" + e.getMessage();
        }
    }

    private static int parseIntSafe(String val, int fallback) {
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String escapeSql(String s) {
        return s == null ? "" : s.replace("'", "''").trim();
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        for (String pair : query.split("&")) {
            int idx = pair.indexOf("=");
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
