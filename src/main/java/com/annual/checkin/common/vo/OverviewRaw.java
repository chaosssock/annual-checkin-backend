package com.annual.checkin.common.vo;

import lombok.Data;

/** 总览原始计数（Mapper 聚合结果）。 */
@Data
public class OverviewRaw {
    private long expected;
    private long arrived;
    private long guestArrived;
}
