package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 大屏最近签到记录。 */
@Data
public class RecentCheckinVO {
    private Long employeeId;
    private String name;
    private String deptName;
    private String avatarUrl;

    // LocalDateTime 无 OffsetSeconds 字段，不能用 XXX；东八区固定，用字面量偏移
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime checkedAt;
}
