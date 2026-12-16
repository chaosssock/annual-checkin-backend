package com.annual.checkin.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 手机号 AES-GCM 加解密。密钥来自配置 app.phone-aes-key（生产必须外部环境注入）。
 * 密文格式：Base64(12字节IV + 密文+tag)。种子数据 phone_encrypted 为 VARBINARY 可直接存 Base64 字符串字节。
 */
@Slf4j
@Component
public class AesUtil {

    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] key;

    public AesUtil(@Value("${app.phone-aes-key:annual-checkin-dev-key-32byte!}") String key) {
        // 取前 32 字节作为 AES-256 密钥；不足则补零，保证 dev 也能启动
        byte[] raw = key.getBytes(StandardCharsets.UTF_8);
        this.key = new byte[32];
        System.arraycopy(raw, 0, this.key, 0, Math.min(raw.length, 32));
    }

    /** 明文手机号 → Base64 密文字符串（null 安全）。 */
    public String encrypt(String plain) {
        if (plain == null || plain.isBlank()) return null;
        try {
            byte[] iv = new byte[IV_LEN];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("手机号加密失败", e);
        }
    }

    /** Base64 密文 → 明文；解密失败返回 null（不抛出，避免拖垮导出）。 */
    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) return null;
        try {
            // 兼容 byte[] 存的字符串
            String s = cipherText.trim();
            byte[] all = Base64.getDecoder().decode(s);
            if (all.length <= IV_LEN) return null;
            byte[] iv = new byte[IV_LEN];
            byte[] ct = new byte[all.length - IV_LEN];
            System.arraycopy(all, 0, iv, 0, IV_LEN);
            System.arraycopy(all, IV_LEN, ct, 0, ct.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("手机号解密失败（可能非本系统加密数据）: {}", e.getMessage());
            return null;
        }
    }

    /** 脱敏：138****5678。 */
    public static String mask(String phone) {
        if (phone == null || phone.length() < 7) return phone;
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
