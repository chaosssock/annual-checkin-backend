package com.annual.checkin.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.util.TimeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 大屏 SSE 连接池 + 状态版本号。
 *
 * 设计要点：
 * - 版本号只在「业务数据变更」时递增（签到、头像/祝福语审核、抽奖、模式切换）。
 *   动态码、serverTime 是确定性/展示字段，不计入版本 —— 否则 poll 永远 changed=true。
 * - stats 心跳每 5s 主动推一次统计（不带版本号变更），让大屏数字保持新鲜。
 * - ping 每 20s 保活，防止 NAT / 代理掐断长连接。
 * - 单个 emitter 发送失败只移除自己，不影响其他大屏。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScreenSseHub {

    /** SSE 连接超时：30 分钟；前端 EventSource 会自动重连 */
    private static final long EMITTER_TIMEOUT = 30 * 60 * 1000L;

    private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final AtomicLong version = new AtomicLong(1);
    private final ObjectMapper objectMapper;
    private final StatsService statsService;
    private final EventMapper eventMapper;

    public long currentVersion() {
        return version.get();
    }

    private Long currentEventId() {
        Event e = eventMapper.selectOne(Wrappers.<Event>lambdaQuery()
                .orderByAsc(Event::getId).last("LIMIT 1"));
        return e == null ? 1L : e.getId();
    }

    /** 业务变更：递增版本号并把事件推给所有大屏。 */
    public long bumpAndBroadcast(String eventName, Object data) {
        long v = version.incrementAndGet();
        broadcast(eventName, data);
        return v;
    }

    /** 新建一条 SSE 连接，注册清理回调，并立即下发版本号与统计快照。 */
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT);
        emitters.add(emitter);
        Runnable remove = () -> emitters.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());

        // 首帧：先发一条 connected，带当前版本号，便于前端初始化轮询基准
        Map<String, Object> hello = Map.of("version", version.get(), "serverTime", TimeUtil.nowIso());
        send(emitter, "connected", hello);
        return emitter;
    }

    /** stats 心跳：每 5s 推一次统计，不递增版本号。 */
    @Scheduled(fixedDelay = 5000)
    public void pushStats() {
        if (emitters.isEmpty()) return;
        Long eventId = currentEventId();
        Object stats;
        try {
            stats = Map.of(
                    "overview", statsService.overview(eventId),
                    "departments", statsService.departments(eventId));
        } catch (Exception e) {
            log.warn("推送 stats 心跳失败", e);
            return;
        }
        broadcast("stats", stats);
    }

    /** 保活心跳：每 20s 一次。 */
    @Scheduled(fixedDelay = 20000)
    public void ping() {
        if (emitters.isEmpty()) return;
        broadcast("ping", Map.of("serverTime", TimeUtil.nowIso()));
    }

    private void broadcast(String eventName, Object data) {
        if (emitters.isEmpty()) return;
        for (SseEmitter emitter : emitters) {
            send(emitter, eventName, data);
        }
    }

    private void send(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(toJson(data)));
        } catch (IOException | IllegalStateException e) {
            // 连接已断开：移除即可，单个失败不影响其他大屏
            emitters.remove(emitter);
        }
    }

    private String toJson(Object data) {
        if (data instanceof String s) return s;
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            return "{}";
        }
    }

    public int connectionCount() {
        return emitters.size();
    }
}
