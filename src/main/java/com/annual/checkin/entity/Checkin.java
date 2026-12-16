package com.annual.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("checkins")
public class Checkin {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long eventId;
    private Long employeeId;
    private LocalDateTime checkedAt;
    private String source;
    private String verifyMethod;
    private Integer geoDistanceM;
    private Integer geoAccuracyM;
    private Long operatorId;
    private String remark;
    private String ip;
    private String userAgent;
}
