package com.annual.checkin.event;

import com.annual.checkin.service.ScreenSseHub;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 把业务变更事件转成大屏 SSE 广播。
 *
 * 用 AFTER_COMMIT：数据真正落库后才推送，避免事务回滚导致大屏显示不存在的数据。
 * fallbackExecution=true：非事务上下文发布的事件（如模式切换）也会处理。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScreenEventListener {

    private final ScreenSseHub hub;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onScreenEvent(ScreenEvent event) {
        try {
            long v = hub.bumpAndBroadcast(event.getEventName(), event.getData());
            log.debug("大屏事件广播: {} (version={})", event.getEventName(), v);
        } catch (Exception e) {
            // 推送失败不能影响已提交的业务操作
            log.warn("大屏事件广播失败: {}", event.getEventName(), e);
        }
    }
}
