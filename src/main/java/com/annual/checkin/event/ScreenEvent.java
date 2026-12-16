package com.annual.checkin.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 大屏业务变更事件。签到/头像审核/祝福语审核/抽奖/模式切换均发布此事件。
 * 由 ScreenEventListener 在事务提交后广播到所有大屏 SSE 连接，并递增版本号。
 */
@Getter
public class ScreenEvent extends ApplicationEvent {

    /** 事件类型：checkin / avatar / wish / lottery / mode */
    private final String eventName;
    /** 事件数据（Map 或 VO，能被 Jackson 序列化即可） */
    private final Object data;

    public ScreenEvent(Object source, String eventName, Object data) {
        super(source);
        this.eventName = eventName;
        this.data = data;
    }
}
