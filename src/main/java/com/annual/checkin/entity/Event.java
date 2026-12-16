package com.annual.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("events")
public class Event {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDateTime checkinOpenAt;
    private LocalDateTime checkinCloseAt;
    private BigDecimal venueLat;
    private BigDecimal venueLng;
    private Integer geoRadiusM;
    private Integer geoAccuracyLimitM;
    private Boolean dynamicCodeEnabled;
    private Integer dynamicCodePeriodSec;
    private String dynamicCodeSecret;
    private Boolean wishAutoApprove;
    private String screenMode;
    private Integer screenAutoRotateSec;
    private Boolean screenShowAvatar;
    private Boolean guestCanLottery;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
