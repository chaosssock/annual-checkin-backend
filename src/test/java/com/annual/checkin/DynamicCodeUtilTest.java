package com.annual.checkin;

import com.annual.checkin.util.DynamicCodeUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DynamicCodeUtilTest {

    private static final String SECRET = "test-secret";
    private static final int PERIOD = 30;

    @Test
    void 生成的是四位数字() {
        String code = DynamicCodeUtil.generate(SECRET, PERIOD, 1_700_000_000_000L);
        assertTrue(code.matches("\\d{4}"), "实际=" + code);
    }

    @Test
    void 同一时间片内码稳定() {
        // 1_700_000_000s 位于时间片 56_666_666 的中段，+5s 仍在同片；+30s 才跨片
        long t = 1_700_000_000_000L;
        assertEquals(DynamicCodeUtil.generate(SECRET, PERIOD, t),
                     DynamicCodeUtil.generate(SECRET, PERIOD, t + 5_000));
    }

    @Test
    void 跨时间片码改变() {
        String a = DynamicCodeUtil.generate(SECRET, PERIOD, 1_700_000_000_000L);
        String b = DynamicCodeUtil.generate(SECRET, PERIOD, 1_700_000_030_000L);
        assertNotEquals(a, b);
    }

    @Test
    void 不同密钥码不同() {
        long t = 1_700_000_000_000L;
        assertNotEquals(DynamicCodeUtil.generate("secret-a", PERIOD, t),
                        DynamicCodeUtil.generate("secret-b", PERIOD, t));
    }

    @Test
    void 当前时间片校验通过() {
        long t = 1_700_000_000_000L;
        String code = DynamicCodeUtil.generate(SECRET, PERIOD, t);
        assertTrue(DynamicCodeUtil.verify(SECRET, PERIOD, t, code));
    }

    @Test
    void 上一时间片仍可接受_三十秒宽限() {
        long now = 1_700_000_000_000L;
        long prev = now - 30_000L;
        String prevCode = DynamicCodeUtil.generate(SECRET, PERIOD, prev);
        assertTrue(DynamicCodeUtil.verify(SECRET, PERIOD, now, prevCode),
                "宽限窗口内上一码应通过");
    }

    @Test
    void 上上个时间片拒绝() {
        long now = 1_700_000_000_000L;
        String tooOld = DynamicCodeUtil.generate(SECRET, PERIOD, now - 60_000L);
        assertFalse(DynamicCodeUtil.verify(SECRET, PERIOD, now, tooOld));
    }

    @Test
    void 错误码与非数字拒绝() {
        long t = 1_700_000_000_000L;
        assertFalse(DynamicCodeUtil.verify(SECRET, PERIOD, t, "0000".equals(
                DynamicCodeUtil.generate(SECRET, PERIOD, t)) ? "9999" : "0000"));
        assertFalse(DynamicCodeUtil.verify(SECRET, PERIOD, t, "abcd"));
        assertFalse(DynamicCodeUtil.verify(SECRET, PERIOD, t, null));
        assertFalse(DynamicCodeUtil.verify(SECRET, PERIOD, t, "123"));
    }

    @Test
    void 到期时间计算正确() {
        // 1_700_000_005s 属于时间片 [1_699_999_980, 1_700_000_010)，到期于 1_700_000_010s
        long t = 1_700_000_005_000L;
        assertEquals(1_700_000_010_000L, DynamicCodeUtil.expireAtMillis(PERIOD, t));
        assertEquals(5L, DynamicCodeUtil.remainingSeconds(PERIOD, t));
    }
}
