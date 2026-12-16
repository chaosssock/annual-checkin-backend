package com.annual.checkin;

import com.annual.checkin.common.vo.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 回归测试：VO 的时间字段必须能序列化成契约要求的 ISO-8601 东八区格式。
 *
 * 历史 bug：@JsonFormat 用 XXX 偏移格式配合 LocalDateTime 会抛
 * UnsupportedTemporalTypeException: OffsetSeconds（LocalDateTime 无偏移字段）。
 * 改为字面量 '+08:00' 后修复。此测试确保不再回归。
 */
class VoJsonSerializationTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private static final LocalDateTime T = LocalDateTime.of(2027, 1, 15, 18, 5, 12);

    @Test
    void 最近签到时间序列化为ISO东八区() throws Exception {
        RecentCheckinVO vo = new RecentCheckinVO();
        vo.setCheckedAt(T);
        String json = mapper.writeValueAsString(vo);
        assertTrue(json.contains("2027-01-15T18:05:12+08:00"), json);
    }

    @Test
    void 头像墙格子时间可序列化_含未签到null() throws Exception {
        WallSlotVO signed = new WallSlotVO();
        signed.setCheckedAt(T);
        assertTrue(mapper.writeValueAsString(signed).contains("+08:00"));

        WallSlotVO unsigned = new WallSlotVO();
        unsigned.setCheckedAt(null);
        // 裸 ObjectMapper 默认输出 null 字段，未签到格子的 checkedAt 必须是 null 且不抛异常
        String json = mapper.writeValueAsString(unsigned);
        assertTrue(json.contains("\"checkedAt\":null"), json);
    }

    @Test
    void 祝福语与中奖记录时间可序列化() throws Exception {
        WishVO wish = new WishVO();
        wish.setCreatedAt(T);
        assertTrue(mapper.writeValueAsString(wish).contains("+08:00"));

        WinnerVO winner = new WinnerVO();
        winner.setDrawnAt(T);
        assertTrue(mapper.writeValueAsString(winner).contains("+08:00"));
    }
}
