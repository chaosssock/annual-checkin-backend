package com.annual.checkin.common.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 大屏全量状态快照（对应 OpenAPI ScreenState）。 */
@Data
public class ScreenStateVO {
    private String eventName;
    /** main / wall / wish / lottery / curve */
    private String mode;
    private int autoRotateSec;
    private boolean showAvatar;
    private String serverTime;
    private String dynamicCode;
    private String dynamicCodeExpireAt;
    private OverviewVO overview;
    private List<DeptStatVO> departments = new ArrayList<>();
    private List<RecentCheckinVO> recentCheckins = new ArrayList<>();
    private List<WallSlotVO> wallSlots = new ArrayList<>();
    private List<WishVO> wishes = new ArrayList<>();
    private List<TimelinePointVO> timeline = new ArrayList<>();
    private LotteryVO lottery;
    /** 状态版本号，轮询时用于判断是否变更 */
    private long version;
}
