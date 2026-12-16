package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 大屏中奖记录。 */
@Data
public class WinnerVO {
    /** 中奖记录 ID（后台作废时用；大屏列表为 null）。 */
    private Long id;
    private String empNo;
    private String status;
    private Long employeeId;
    private String name;
    private String deptName;
    private String avatarUrl;
    private String prizeName;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime drawnAt;
}
