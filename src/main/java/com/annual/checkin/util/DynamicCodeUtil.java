package com.annual.checkin.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * 大屏动态码：HMAC-SHA256(secret, 时间片) 取前 4 位数字。
 * 校验时接受「当前时间片」与「上一时间片」（30 秒宽限）。
 */
public final class DynamicCodeUtil {

    private static final String ALGORITHM = "HmacSHA256";

    private DynamicCodeUtil() {}

    /**
     * 生成指定时间片的 4 位动态码。
     *
     * @param secret   密钥
     * @param periodSec 周期秒数
     * @param epochMillis 毫秒时间戳
     * @return 4 位数字字符串（高位补 0）
     */
    public static String generate(String secret, int periodSec, long epochMillis) {
        long slot = epochMillis / 1000L / periodSec;
        return generateForSlot(secret, slot);
    }

    public static String generateForSlot(String secret, long slot) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            byte[] bytes = mac.doFinal(Long.toString(slot).getBytes(StandardCharsets.UTF_8));

            // 从摘要字节中取无符号数值，转换为 0..9999
            long value = 0;
            for (int i = 0; i < 8 && i < bytes.length; i++) {
                value = (value << 8) | (bytes[i] & 0xFFL);
            }
            int code = (int) Math.floorMod(value, 10_000L);
            return String.format("%04d", code);
        } catch (Exception e) {
            throw new IllegalStateException("生成动态码失败", e);
        }
    }

    /**
     * 校验动态码（接受当前与上一时间片）。
     */
    public static boolean verify(String secret, int periodSec, long epochMillis, String input) {
        if (input == null || !input.matches("\\d{4}")) {
            return false;
        }
        long slot = epochMillis / 1000L / periodSec;
        return constantTimeEquals(input, generateForSlot(secret, slot))
                || constantTimeEquals(input, generateForSlot(secret, slot - 1));
    }

    /** 当前时间片的到期时间（ISO 毫秒）。 */
    public static long expireAtMillis(int periodSec, long epochMillis) {
        long nextSlot = epochMillis / 1000L / periodSec + 1;
        return nextSlot * periodSec * 1000L;
    }

    /** 当前码的剩余有效秒数（含上一码宽限）。 */
    public static long remainingSeconds(int periodSec, long epochMillis) {
        return expireAtMillis(periodSec, epochMillis) / 1000L - epochMillis / 1000L;
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}
