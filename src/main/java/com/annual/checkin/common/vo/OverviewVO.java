package com.annual.checkin.common.vo;

import lombok.Data;

/**
 * 总览统计。同时用于后台 /api/admin/stats/overview 与大屏 state.overview。
 * 大屏只取 expected/arrived/guestArrived/rate 四个字段，多返回字段对前端无影响。
 */
@Data
public class OverviewVO {
    /** 应到人数（不含外部嘉宾） */
    private long expected;
    /** 实到人数（不含外部嘉宾） */
    private long arrived;
    /** 外部嘉宾已到 */
    private long guestArrived;
    /** 实到率 0..1 */
    private double rate;
    /** 校验方式分布 */
    private VerifyMethodVO byVerifyMethod;
    /** 待审核头像数 */
    private long pendingAvatars;
    /** 待审核祝福语数 */
    private long pendingWishes;
}
