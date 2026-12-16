package com.annual.checkin.common;

/**
 * 限流器抽象。dev 用内存实现，prod 可切 Redis 实现。
 */
public interface RateLimiter {

    /**
     * 判断是否允许本次操作。
     *
     * @param key 限流键（如 "login:192.168.1.1"）
     * @param max 窗口内最大次数
     * @param windowSeconds 窗口秒数
     * @return true = 允许
     */
    boolean allow(String key, int max, int windowSeconds);
}
