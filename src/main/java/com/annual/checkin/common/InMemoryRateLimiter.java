package com.annual.checkin.common;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存滑动窗口限流（单机 dev/单实例部署可用）。
 * 多实例生产环境请切换到 Redis 实现。
 */
@Component
public class InMemoryRateLimiter implements RateLimiter {

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    @Override
    public synchronized boolean allow(String key, int max, int windowSeconds) {
        long now = System.currentTimeMillis();
        long windowMs = windowSeconds * 1000L;
        Deque<Long> q = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!q.isEmpty() && now - q.peekFirst() > windowMs) {
            q.pollFirst();
        }
        if (q.size() >= max) {
            return false;
        }
        q.addLast(now);
        // 简单清理，避免长期运行内存泄漏
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> e.getValue().isEmpty());
        }
        return true;
    }
}
