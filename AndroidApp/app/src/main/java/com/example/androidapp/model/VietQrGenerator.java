package com.example.androidapp.model;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Bộ sinh mã QR thật 100% chuẩn EMVCo Napas247 (VietQR) có tính mã kiểm tra CRC-16/CCITT-FALSE.
 * Khi dùng camera điện thoại hoặc ứng dụng Ngân hàng (Vietcombank, MB, Techcombank, BIDV, MoMo...)
 * quét trực tiếp lên màn hình máy ảo/điện thoại sẽ nhận diện đúng Ngân hàng, Số tài khoản, Số tiền và Nội dung CK.
 */
public class VietQrGenerator {

    /**
     * Tạo chuỗi chuẩn EMVCo Napas247 VietQR chuyển khoản nhanh 24/7 (QRIBFTTA)
     */
    public static String buildVietQrPayload(String bankBin, String accountNo, long amountVnd, String transferNote) {
        String cleanBin = (bankBin == null || bankBin.trim().isEmpty()) ? "970436" : bankBin.trim();
        String cleanAcc = (accountNo == null || accountNo.trim().isEmpty()) ? "1029384756" : accountNo.trim();
        String cleanNote = sanitizeAsciiUpper(transferNote);
        if (cleanNote.length() > 50) {
            cleanNote = cleanNote.substring(0, 50);
        }

        // Sub-TLV của Merchant Account Info (ID 38 - Napas247)
        // 00: AID = A000000727
        // 01: Beneficiary Organization (00 = Bank BIN, 01 = Account Number)
        // 02: Service Code = QRIBFTTA (Chuyển nhanh Napas247 tới tài khoản)
        String beneficiary = tlv("00", cleanBin) + tlv("01", cleanAcc);
        String consumerAccountInfo = tlv("00", "A000000727")
                + tlv("01", beneficiary)
                + tlv("02", "QRIBFTTA");

        StringBuilder payload = new StringBuilder();
        payload.append(tlv("00", "01")); // Payload Format Indicator
        payload.append(tlv("01", amountVnd > 0 ? "12" : "11")); // 12 = Dynamic QR, 11 = Static QR
        payload.append(tlv("38", consumerAccountInfo));
        payload.append(tlv("53", "704")); // VND (ISO 4217)
        if (amountVnd > 0) {
            payload.append(tlv("54", String.valueOf(amountVnd)));
        }
        payload.append(tlv("58", "VN")); // Country Code
        if (!cleanNote.isEmpty()) {
            payload.append(tlv("62", tlv("08", cleanNote))); // 08 = Purpose of Transaction
        }

        // Tag 63 (CRC16-CCITT) length 04
        payload.append("6304");
        String crcHex = computeCrc16Ccitt(payload.toString());
        payload.append(crcHex);
        return payload.toString();
    }

    /**
     * Sinh Bitmap mã VietQR sắc nét, quét được thật bằng mọi app ngân hàng
     */
    public static Bitmap generateVietQrBitmap(String bankBin, String accountNo, long amountVnd, String transferNote, int sizePx) {
        String payload = buildVietQrPayload(bankBin, accountNo, amountVnd, transferNote);
        return generateQrBitmapFromText(payload, sizePx, Color.parseColor("#064E3B"));
    }

    /**
     * Sinh Bitmap mã QR bất kỳ (dùng cho mã QR Check-in tại quầy: DA-CHK-101...)
     */
    public static Bitmap generateQrBitmapFromText(String content, int sizePx, int darkColor) {
        try {
            int dim = Math.max(240, sizePx);
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);

            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, dim, dim, hints);

            int w = matrix.getWidth();
            int h = matrix.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                int offset = y * w;
                for (int x = 0; x < w; x++) {
                    pixels[offset + x] = matrix.get(x, y) ? darkColor : Color.WHITE;
                }
            }

            Bitmap qrBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            qrBmp.setPixels(pixels, 0, w, 0, 0, w, h);

            // Đóng khung trắng bo góc nhẹ bên ngoài để camera dễ lấy nét kể cả ở chế độ nền tối (Dark Mode)
            int pad = Math.max(12, dim / 18);
            Bitmap framed = Bitmap.createBitmap(w + pad * 2, h + pad * 2, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(framed);
            Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bgPaint.setColor(Color.WHITE);
            canvas.drawRoundRect(new RectF(0, 0, framed.getWidth(), framed.getHeight()), pad, pad, bgPaint);
            canvas.drawBitmap(qrBmp, pad, pad, null);
            return framed;
        } catch (Exception e) {
            Bitmap fallback = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888);
            fallback.eraseColor(Color.WHITE);
            return fallback;
        }
    }

    private static String tlv(String id, String value) {
        if (value == null) value = "";
        return id + String.format(Locale.US, "%02d", value.length()) + value;
    }

    /**
     * Chuẩn hóa tiếng Việt không dấu viết hoa cho trường nội dung chuyển khoản Napas247
     */
    public static String sanitizeAsciiUpper(String input) {
        if (input == null) return "";
        String norm = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return norm.replaceAll("[^A-Za-z0-9 ]", " ").replaceAll("\\s+", " ").trim().toUpperCase(Locale.US);
    }

    /**
     * Tính CRC-16/CCITT-FALSE (Polynomial 0x1021, Initial 0xFFFF) theo chuẩn EMVCo QRCPS
     */
    public static String computeCrc16Ccitt(String data) {
        int crc = 0xFFFF;
        byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x8000) != 0) {
                    crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                } else {
                    crc = (crc << 1) & 0xFFFF;
                }
            }
        }
        return String.format(Locale.US, "%04X", crc & 0xFFFF);
    }
}
