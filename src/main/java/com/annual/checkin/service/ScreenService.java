package com.annual.checkin.service;

import com.annual.checkin.common.vo.*;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.mapper.LotteryMapper;
import com.annual.checkin.mapper.ScreenMapper;
import com.annual.checkin.util.DynamicCodeUtil;
import com.annual.checkin.util.TimeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 大屏全量状态快照服务（首屏加载 + 轮询降级的统一数据源）。 */
@Service
@RequiredArgsConstructor
public class ScreenService {

    private final EventMapper eventMapper;
    private final ScreenMapper screenMapper;
    private final LotteryMapper lotteryMapper;
    private final StatsService statsService;
    private final ScreenSseHub hub;

    /** 构建大屏全量状态。 */
    public ScreenStateVO snapshot() {
        Event event = eventMapper.selectOne(Wrappers.<Event>lambdaQuery()
                .orderByAsc(Event::getId).last("LIMIT 1"));
        ScreenStateVO s = new ScreenStateVO();
        if (event == null) {
            s.setServerTime(TimeUtil.nowIso());
            s.setMode("main");
            s.setVersion(hub.currentVersion());
            s.setOverview(new OverviewVO());
            s.setLottery(new LotteryVO());
            return s;
        }

        Long eventId = event.getId();
        s.setEventName(event.getName());
        s.setMode(event.getScreenMode() == null ? "main" : event.getScreenMode());
        s.setAutoRotateSec(event.getScreenAutoRotateSec() == null ? 0 : event.getScreenAutoRotateSec());
        s.setShowAvatar(!Boolean.FALSE.equals(event.getScreenShowAvatar()));
        s.setServerTime(TimeUtil.nowIso());

        // 动态码：仅在开启时下发当前码与到期时间
        if (Boolean.TRUE.equals(event.getDynamicCodeEnabled())) {
            long now = System.currentTimeMillis();
            int period = event.getDynamicCodePeriodSec() == null ? 30 : event.getDynamicCodePeriodSec();
            s.setDynamicCode(DynamicCodeUtil.generate(event.getDynamicCodeSecret(), period, now));
            LocalDateTime expire = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(DynamicCodeUtil.expireAtMillis(period, now)), ZoneOffset.ofHours(8));
            s.setDynamicCodeExpireAt(TimeUtil.iso(expire));
        }

        // 统计
        s.setOverview(statsService.overview(eventId));
        s.setDepartments(statsService.departments(eventId));
        s.setTimeline(statsService.timeline(eventId, 5));

        // 最近签到 / 头像墙格子 / 祝福语
        s.setRecentCheckins(screenMapper.recentCheckins(eventId, 20));
        List<WallSlotVO> slots = screenMapper.wallSlots(eventId);
        for (int i = 0; i < slots.size(); i++) {
            WallSlotVO slot = slots.get(i);
            slot.setSlotIndex(i);
            String name = slot.getName();
            slot.setInitial(name == null || name.isBlank() ? "?" : name.substring(0, 1));
        }
        s.setWallSlots(slots);
        s.setWishes(screenMapper.approvedWishes(eventId));

        // 抽奖
        LotteryVO lottery = new LotteryVO();
        lottery.setCurrentPrize(screenMapper.currentPrize(eventId));
        lottery.setWinners(lotteryMapper.confirmedWinners(eventId));
        s.setLottery(lottery);

        s.setVersion(hub.currentVersion());
        return s;
    }
}
