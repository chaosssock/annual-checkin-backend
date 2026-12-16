package com.annual.checkin.util;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * 大屏/统计接口的时间序列化工具。
 *
 * 全局 spring.jackson.date-format 会把时间序列化成 "yyyy-MM-dd HH:mm:ss"，
 * 与 OpenAPI 契约要求的 ISO-8601 (2027-01-15T18:05:12+08:00) 不一致。
 * 因此对外 VO 的时间字段统一用 String，经此类格式化，输出完全可控。
 */
public final class TimeUtil {

    public static final ZoneOffset ZONE = ZoneOffset.ofHours(8);
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private TimeUtil() {}

    /** LocalDateTime 按东八区补偏移后输出 ISO-8601。null 安全。 */
    public static String iso(LocalDateTime t) {
        if (t == null) return null;
        return t.atOffset(ZONE).format(ISO);
    }

    /** 当前时刻的 ISO-8601（东八区）。 */
    public static String nowIso() {
        return OffsetDateTime.now(ZONE).format(ISO);
    }
}
