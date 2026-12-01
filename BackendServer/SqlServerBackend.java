import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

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

        // API 7: Tạo đơn đặt sân (Đặt trước hoặc Khách vãng lai) và trả về MaDatSan thật từ SQL Server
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

                String userSubquery = (walkin == 1)
                        ? "NULL"
                        : "(SELECT TOP 1 MaNguoiDung FROM NGUOI_DUNG WHERE SoDienThoai = N'" + phone + "')";
                String sql = "SET NOCOUNT ON; INSERT INTO DAT_SAN (MaSan, MaNguoiDung, NgayChoi, GioBatDau, GioKetThuc, KhungGio, "
                        + "TienSanTamTinh, TienCoc30PhanTram, TrangThaiDatSan, MaChuoiCoDinh, LaKhachVangLai, TenKhachVangLai, SdtKhachVangLai, TienTraTruoc) "
                        + "VALUES (" + courtId + ", " + userSubquery + ", N'" + date + "', " + from + ", " + to
                        + ", N'" + slot + "', " + fee + ", " + dep + ", N'" + status + "', "
                        + (series.isEmpty() ? "NULL" : "N'" + series + "'") + ", " + walkin
                        + ", N'" + custName + "', N'" + phone + "', " + prepaid + "); "
                        + "SELECT CONCAT('OK|', CAST(SCOPE_IDENTITY() AS INT));";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.startsWith("OK|") ? res : "ERR|BookingFailed");
            }
        });

        // API 7b: Cập nhật trạng thái / gia hạn / tiền sân của đơn đặt sân trong SQL Server
        server.createContext("/api/booking/update", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> p = parseQuery(exchange.getRequestURI().getRawQuery());
                int id = parseIntSafe(p.getOrDefault("id", "0"), 0);
                String status = escapeSql(p.getOrDefault("status", ""));
                int extraMin = parseIntSafe(p.getOrDefault("extraMin", "-1"), -1);
                int fee = parseIntSafe(p.getOrDefault("fee", "-1"), -1);
                int courtId = parseIntSafe(p.getOrDefault("court", "0"), 0);
                String date = escapeSql(p.getOrDefault("date", ""));
                int from = parseIntSafe(p.getOrDefault("from", "-1"), -1);

                List<String> sets = new ArrayList<>();
                if (!status.isEmpty()) sets.add("TrangThaiDatSan = N'" + status + "'");
                if (extraMin >= 0) sets.add("PhutGiaHan = " + extraMin);
                if (fee >= 0) sets.add("TienSanTamTinh = " + fee);
                if (sets.isEmpty()) {
                    sendResponse(exchange, 400, "ERR|NoFields");
                    return;
                }

                String whereClause = (id > 0)
                        ? ("MaDatSan = " + id)
                        : ("MaSan = " + courtId + " AND NgayChoi = N'" + date + "' AND GioBatDau = " + from);
                String sql = "SET NOCOUNT ON; UPDATE DAT_SAN SET " + String.join(", ", sets)
                        + " WHERE " + whereClause + "; SELECT 'OK|UpdatedBooking';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|UpdatedBooking" : "ERR|UpdateBookingFailed");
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

        // API 10: Lưu / Cập nhật Voucher khuyến mãi vào KHUYEN_MAI
        server.createContext("/api/voucher/save", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                Map<String, String> p = parseQuery(exchange.getRequestURI().getRawQuery());
                String code = escapeSql(p.getOrDefault("code", "")).toUpperCase();
                int pct = parseIntSafe(p.getOrDefault("pct", "10"), 10);
                String desc = escapeSql(p.getOrDefault("desc", ""));
                int fromH = parseIntSafe(p.getOrDefault("from", "-1"), -1);
                int toH = parseIntSafe(p.getOrDefault("to", "-1"), -1);
                int active = parseIntSafe(p.getOrDefault("active", "1"), 1);

                if (code.isEmpty()) {
                    sendResponse(exchange, 400, "ERR|MissingCode");
                    return;
                }
                String fSql = (fromH >= 0 && toH > fromH) ? String.valueOf(fromH) : "NULL";
                String tSql = (fromH >= 0 && toH > fromH) ? String.valueOf(toH) : "NULL";
                String sql = "SET NOCOUNT ON; IF EXISTS (SELECT 1 FROM KHUYEN_MAI WHERE MaCode = N'" + code + "') "
                        + "UPDATE KHUYEN_MAI SET PhanTramGiam = " + pct + ", MoTa = N'" + desc
                        + "', GioApDungTu = " + fSql + ", GioApDungDen = " + tSql + ", DangBat = " + active
                        + " WHERE MaCode = N'" + code + "'; "
                        + "ELSE INSERT INTO KHUYEN_MAI (MaCode, PhanTramGiam, MoTa, GioApDungTu, GioApDungDen, DangBat) "
                        + "VALUES (N'" + code + "', " + pct + ", N'" + desc + "', " + fSql + ", " + tSql + ", " + active + "); "
                        + "SELECT 'OK|SavedVoucher';";
                String res = runSqlCmd(sql);
                sendResponse(exchange, 200, res.contains("OK|") ? "OK|SavedVoucher" : "ERR|VoucherFailed");
            }
        });

        // API 11: Đồng bộ chiều ĐỌC (SQL Server -> Android App) toàn bộ dữ liệu bền vững khi khởi động lại App / Máy ảo
        server.createContext("/api/sync/state", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String sql = "SET NOCOUNT ON; "
                        + "SELECT CONCAT('COURT|', MaSan, '|', REPLACE(ISNULL(TenSan,N''),'|','/'), '|', REPLACE(ISNULL(MoTa,N''),'|','/'), '|', GiaMoiGio, '|', TrangThai) "
                        + "FROM SAN_CAU_LONG ORDER BY MaSan ASC; "
                        + "SELECT CONCAT('SERVICE|', MaDV, '|', REPLACE(ISNULL(TenDV,N''),'|','/'), '|', DonGia, '|', REPLACE(ISNULL(DonViTinh,N''),'|','/'), '|', SoLuongTon, '|', ISNULL(DanhMuc,N'drink')) "
                        + "FROM DICH_VU ORDER BY MaDV ASC; "
                        + "SELECT CONCAT('BOOKING|', d.MaDatSan, '|', d.MaSan, '|', REPLACE(ISNULL(s.TenSan, CONCAT(N'Sân ', d.MaSan)),'|','/'), '|', "
                        + "REPLACE(COALESCE(NULLIF(d.TenKhachVangLai,N''), u.HoTen, N'Nguyễn Minh Khang'),'|','/'), '|', "
                        + "REPLACE(COALESCE(NULLIF(d.SdtKhachVangLai,N''), u.SoDienThoai, N'0901234567'),'|','/'), '|', "
                        + "d.NgayChoi, '|', d.GioBatDau, '|', d.GioKetThuc, '|', d.TienSanTamTinh, '|', d.TienCoc30PhanTram, '|', d.TrangThaiDatSan, '|', "
                        + "ISNULL(d.MaChuoiCoDinh, N''), '|', d.PhutGiaHan, '|', CASE WHEN d.LaKhachVangLai = 1 THEN 1 ELSE 0 END, '|', d.TienTraTruoc) "
                        + "FROM DAT_SAN d LEFT JOIN SAN_CAU_LONG s ON d.MaSan = s.MaSan LEFT JOIN NGUOI_DUNG u ON d.MaNguoiDung = u.MaNguoiDung "
                        + "ORDER BY d.MaDatSan DESC; "
                        + "SELECT CONCAT('INVOICE|', REPLACE(ISNULL(h.MaPhieu,N''),'|','/'), '|', h.NgayLap, '|', REPLACE(ISNULL(h.TenSan,N'Sân 1'),'|','/'), '|', "
                        + "h.TienSanThucTe, '|', h.TienDichVu, '|', h.TienCocDaTru, '|', h.TienThuTaiQuay, '|', "
                        + "CASE WHEN h.LaKhachVangLai = 1 THEN 1 ELSE 0 END, '|', REPLACE(ISNULL(h.TenKhachHang,N'Khách hàng'),'|','/'), '|', "
                        + "REPLACE(ISNULL(h.SdtKhachHang,N''),'|','/'), '|', REPLACE(ISNULL(u.HoTen,N'Nguyễn Văn Hùng'),'|','/')) "
                        + "FROM HOA_DON h LEFT JOIN NGUOI_DUNG u ON h.NhanVienThu = u.MaNguoiDung ORDER BY h.MaHD DESC; "
                        + "SELECT CONCAT('VIP|', REPLACE(SoDienThoai,'|',''), '|', DiemVIP) FROM NGUOI_DUNG WHERE VaiTro = N'CUSTOMER'; "
                        + "SELECT CONCAT('VOUCHER|', MaCode, '|', PhanTramGiam, '|', REPLACE(ISNULL(MoTa,N''),'|','/'), '|', "
                        + "ISNULL(CAST(GioApDungTu AS NVARCHAR(10)), N''), '|', ISNULL(CAST(GioApDungDen AS NVARCHAR(10)), N''), '|', "
                        + "CASE WHEN DangBat = 1 THEN 1 ELSE 0 END, '|', SoLanDaDung) FROM KHUYEN_MAI ORDER BY MaKM ASC; "
                        + "SELECT TOP 40 CONCAT('AUDIT|', REPLACE(ISNULL(ThoiDiem,N''),'|','/'), '|', REPLACE(ISNULL(NguoiThucHien,N''),'|','/'), '|', "
                        + "REPLACE(ISNULL(VaiTro,N''),'|','/'), '|', REPLACE(ISNULL(HanhDong,N''),'|','/'), '|', REPLACE(ISNULL(ChiTiet,N''),'|','/')) "
                        + "FROM NHAT_KY_HE_THONG ORDER BY MaNhatKy DESC;";
                List<String> lines = runSqlCmdLines(sql);
                StringBuilder sb = new StringBuilder();
                sb.append("OK|SYNC\n");
                for (String ln : lines) {
                    if (ln.startsWith("COURT|") || ln.startsWith("SERVICE|") || ln.startsWith("BOOKING|")
                            || ln.startsWith("INVOICE|") || ln.startsWith("VIP|")
                            || ln.startsWith("VOUCHER|") || ln.startsWith("AUDIT|")) {
                        sb.append(ln).append("\n");
                    }
                }
                sendResponse(exchange, 200, sb.toString());
            }
        });

        server.setExecutor(Executors.newCachedThreadPool());
        runSqlCmd("SET NOCOUNT ON; ALTER DATABASE BadmintonDB SET AUTO_CLOSE OFF; SELECT COUNT(*) FROM NGUOI_DUNG;");
        ScheduledExecutorService keepAlive = Executors.newSingleThreadScheduledExecutor();
        keepAlive.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                runSqlCmd("SET NOCOUNT ON; SELECT 1 FROM NGUOI_DUNG WHERE MaNguoiDung = 1;");
            }
        }, 45, 45, TimeUnit.SECONDS);

        System.out.println("==================================================");
        System.out.println("SQL Server Backend is running at http://0.0.0.0:8080");
        System.out.println("Connected to: " + SQL_SERVER + " -> " + DB_NAME + " (AUTO_CLOSE=OFF, Pre-warmed)");
        System.out.println("==================================================");
        server.start();
    }

    private static String runSqlCmd(String query) {
        List<String> lines = runSqlCmdLines(query);
        return lines.isEmpty() ? "" : lines.get(0);
    }

    private static List<String> runSqlCmdLines(String query) {
        List<String> result = new ArrayList<>();
        File inFile = null;
        File outFile = null;
        try {
            inFile = File.createTempFile("davies_q_", ".sql");
            outFile = File.createTempFile("davies_o_", ".txt");
            Files.write(inFile.toPath(), query.getBytes(StandardCharsets.UTF_8));

            ProcessBuilder pb = new ProcessBuilder(
                    "sqlcmd", "-S", SQL_SERVER, "-d", DB_NAME, "-h", "-1", "-W",
                    "-f", "65001", "-i", inFile.getAbsolutePath(), "-o", outFile.getAbsolutePath()
            );
            pb.redirectErrorStream(true);
            Process p = pb.start();
            // Drain process stdout/stderr to avoid blocking
            try (BufferedReader errReader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                while (errReader.readLine() != null) { /* drain */ }
            }
            p.waitFor();

            List<String> rawLines = Files.readAllLines(outFile.toPath(), StandardCharsets.UTF_8);
            for (String line : rawLines) {
                if (line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                line = line.trim();
                if (!line.isEmpty()) {
                    result.add(line);
                }
            }
        } catch (Exception e) {
            result.add("ERR|" + e.getMessage());
        } finally {
            if (inFile != null) inFile.delete();
            if (outFile != null) outFile.delete();
        }
        return result;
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
        exchange.getResponseHeaders().set("Connection", "close");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
