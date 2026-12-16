package com.annual.checkin.common.vo;

import lombok.Data;

/** 大屏抽奖当前奖项。 */
@Data
public class CurrentPrizeVO {
    private Long prizeId;
    private String name;
    private int quota;
    private int drawn;
}
