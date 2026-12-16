package com.annual.checkin.common.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 大屏抽奖状态。无抽奖数据时 currentPrize 为 null、winners 为空。 */
@Data
public class LotteryVO {
    private CurrentPrizeVO currentPrize;
    private List<WinnerVO> winners = new ArrayList<>();
}
