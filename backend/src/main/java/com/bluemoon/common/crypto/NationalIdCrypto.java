package com.bluemoon.common.crypto;

import com.bluemoon.common.exception.BlueMoonException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Mã hóa / băm CCCD-CMND (NFR-SEC-004, BR-HOM-007).
 * <ul>
 *   <li>AES-256-GCM: lưu {@code national_id_enc} (IV 12 byte + ciphertext)</li>
 *   <li>HMAC-SHA256: lưu {@code national_id_hash} (hex 64 ký tự) để kiểm tra trùng / tra cứu khớp chính xác</li>
 *   <li>last4: 4 số cuối để hiển thị che bớt</li>
 * </ul>
 * Dùng chung cho HOM, HRM... Khóa cấu hình qua {@code app.crypto.national-id.*} (prod bắt buộc đặt biến môi trường).
 */
@Component
public class NationalIdCrypto {

    public static final Pattern FORMAT = Pattern.compile("^(\\d{9}|\\d{12})$");
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec aesKey;
    private final SecretKeySpec hmacKey;
    private final SecureRandom random = new SecureRandom();

    public NationalIdCrypto(
            @Value("${app.crypto.national-id.aes-key:BlueMoon-DEV-AES-key-change-me-in-production}") String aesSecret,
            @Value("${app.crypto.national-id.hmac-key:BlueMoon-DEV-HMAC-key-change-me-in-production}") String hmacSecret) {
        try {
            // SHA-256 đưa secret về đúng 32 byte cho AES-256
            byte[] k = MessageDigest.getInstance("SHA-256").digest(aesSecret.getBytes(StandardCharsets.UTF_8));
            this.aesKey = new SecretKeySpec(k, "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không khởi tạo được khóa AES", e);
        }
        this.hmacKey = new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** Kết quả bảo vệ CCCD để lưu DB. */
    public record Protected(byte[] cipher, String hash, String last4) {}

    public boolean isValidFormat(String id) {
        return id != null && FORMAT.matcher(id).matches();
    }

    /** Trim; chuỗi rỗng → null. */
    public String normalize(String raw) {
        if (raw == null) return null;
        String t = raw.trim();
        return t.isEmpty() ? null : t;
    }

    /** Kiểm tra định dạng; ném 400 tiếng Việt nếu sai. */
    public String requireValid(String id) {
        if (!isValidFormat(id)) {
            throw BlueMoonException.badRequest("CCCD/CMND không hợp lệ: cần đúng 12 chữ số (CCCD) hoặc 9 chữ số (CMND)");
        }
        return id;
    }

    public Protected protect(String id) {
        requireValid(id);
        return new Protected(encrypt(id), hash(id), id.substring(id.length() - 4));
    }

    public String hash(String id) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            return HexFormat.of().formatHex(mac.doFinal(id.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không băm được CCCD", e);
        }
    }

    public byte[] encrypt(String plain) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[IV_LENGTH + ct.length];
            System.arraycopy(iv, 0, out, 0, IV_LENGTH);
            System.arraycopy(ct, 0, out, IV_LENGTH, ct.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không mã hóa được CCCD", e);
        }
    }

    public String decrypt(byte[] data) {
        try {
            byte[] iv = Arrays.copyOfRange(data, 0, IV_LENGTH);
            byte[] ct = Arrays.copyOfRange(data, IV_LENGTH, data.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không giải mã được CCCD", e);
        }
    }

    /** Dạng che: ****1234 */
    public static String mask(String last4) {
        return last4 == null ? null : "****" + last4;
    }
}
