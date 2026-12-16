package com.annual.checkin;

import com.annual.checkin.common.vo.*;
import com.annual.checkin.entity.Checkin;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.CheckinMapper;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.service.ScreenService;
import com.annual.checkin.service.ScreenSseHub;
import com.annual.checkin.service.StatsService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 集成测试：统计准确性 + 大屏快照 + 版本号。
 *
 * 种子数据：5 名员工（E10001 研发 / E10002 产品 / E10003 研发 / E10004 设计 / E10005 法务-嘉宾），
 * 其中 E10005 是外部嘉宾，不计入 expected/arrived。
 */
@SpringBootTest
class ScreenStatsIntegrationTest {

    @Autowired StatsService statsService;
    @Autowired ScreenService screenService;
    @Autowired ScreenSseHub hub;
    @Autowired CheckinMapper checkinMapper;
    @Autowired EventMapper eventMapper;

    private Long eventId;

    @BeforeEach
    void setUp() {
        Event event = eventMapper.selectOne(Wrappers.<Event>lambdaQuery()
                .orderByAsc(Event::getId).last("LIMIT 1"));
        eventId = event.getId();
        checkinMapper.delete(Wrappers.lambdaQuery());
    }

    /** 插入一条签到记录（直接写库，绕开时间窗/动态码，专注统计逻辑）。 */
    private void insertCheckin(long employeeId, String method, LocalDateTime at) {
        Checkin c = new Checkin();
        c.setEventId(eventId);
        c.setEmployeeId(employeeId);
        c.setCheckedAt(at);
        c.setSource("self");
        c.setVerifyMethod(method);
        checkinMapper.insertIdempotent(c);
    }

    @Test
    void 总览_应到排除嘉宾_实到率正确() {
        // 4 名内部员工签到 2 名 + 1 名嘉宾签到 → expected=4, arrived=2, guestArrived=1, rate=0.5
        insertCheckin(1L, "geo", LocalDateTime.now());
        insertCheckin(2L, "code", LocalDateTime.now());
        insertCheckin(5L, "geo", LocalDateTime.now()); // 嘉宾

        OverviewVO ov = statsService.overview(eventId);
        assertEquals(4, ov.getExpected(), "嘉宾不计入应到");
        assertEquals(2, ov.getArrived(), "嘉宾不计入实到");
        assertEquals(1, ov.getGuestArrived());
        assertEquals(0.5, ov.getRate(), 0.0001);
        // 校验方式分布也排除嘉宾：geo=1(E10001) + code=1(E10002)
        assertEquals(1, ov.getByVerifyMethod().getGeo());
        assertEquals(1, ov.getByVerifyMethod().getCode());
        assertEquals(0, ov.getByVerifyMethod().getManual());
    }

    @Test
    void 部门实到率_研发部两人到一人() {
        insertCheckin(1L, "geo", LocalDateTime.now()); // 研发部 E10001
        // E10003 也是研发部，未签到 → 研发 expected=2, arrived=1, rate=0.5
        List<DeptStatVO> depts = statsService.departments(eventId);
        assertEquals(10, depts.size(), "10 个部门");
        DeptStatVO rd = depts.stream().filter(d -> "研发部".equals(d.getName())).findFirst().orElseThrow();
        assertEquals(2, rd.getExpected());
        assertEquals(1, rd.getArrived());
        assertEquals(0.5, rd.getRate(), 0.0001);

        DeptStatVO legal = depts.stream().filter(d -> "法务部".equals(d.getName())).findFirst().orElseThrow();
        // 法务部只有 E10005（嘉宾），排除后 expected=0
        assertEquals(0, legal.getExpected(), "嘉宾不计入部门应到分母");
        assertEquals(0.0, legal.getRate(), 0.0001);
    }

    @Test
    void 入场曲线_按5分钟分桶() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 16, 18, 0);
        insertCheckin(1L, "geo", base.plusMinutes(1));
        insertCheckin(2L, "geo", base.plusMinutes(2));
        insertCheckin(3L, "geo", base.plusMinutes(6));

        List<TimelinePointVO> timeline = statsService.timeline(eventId, 5);
        assertEquals(2, timeline.size(), "应分为 18:00 与 18:05 两桶");
        assertEquals(2, timeline.get(0).getCount());
        assertTrue(timeline.get(0).getBucket().contains("T18:00:00"), "bucket 为 ISO-8601 字符串");
        assertTrue(timeline.get(0).getBucket().contains("+08:00"));
        assertTrue(timeline.get(1).getBucket().contains("18:05"));
        assertEquals(1, timeline.get(1).getCount());
    }

    @Test
    void 大屏快照_字段完整_头像墙格子按应到人数() {
        insertCheckin(1L, "geo", LocalDateTime.now());
        insertCheckin(5L, "geo", LocalDateTime.now()); // 嘉宾签到

        ScreenStateVO s = screenService.snapshot();
        assertEquals("2026 年度晚会", s.getEventName());
        assertNotNull(s.getServerTime());
        assertTrue(s.getServerTime().contains("+08:00"), "时间为 ISO-8601 东八区格式");
        assertNotNull(s.getDynamicCode(), "动态码开启时应下发当前码");
        assertEquals(4, s.getDynamicCode().length());
        assertEquals(4, s.getOverview().getExpected());
        assertEquals(4, s.getWallSlots().size(), "头像墙只放内部员工：种子 5 人 - 1 嘉宾");
        assertEquals(2, s.getRecentCheckins().size(), "嘉宾也出现在最近签到流中");
        // slotIndex 连续且从 0 开始
        for (int i = 0; i < s.getWallSlots().size(); i++) {
            assertEquals(i, s.getWallSlots().get(i).getSlotIndex());
        }
        // 已签到的格子排前面
        assertEquals(1L, s.getWallSlots().get(0).getEmployeeId());
        assertNotNull(s.getWallSlots().get(0).getCheckedAt());
        assertNotNull(s.getWallSlots().get(0).getInitial());
        assertNotNull(s.getLottery());
    }

    @Test
    void 版本号_初始为1_业务变更后递增() {
        long before = hub.currentVersion();
        assertTrue(before >= 1);
        // 直接触发广播（模拟业务变更），版本号应 +1
        hub.bumpAndBroadcast("test", java.util.Map.of("x", 1));
        assertEquals(before + 1, hub.currentVersion());
    }
}
