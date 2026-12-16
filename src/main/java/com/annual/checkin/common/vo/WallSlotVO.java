package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 头像墙格子：每个应到员工一个格子，未签到时 checkedAt 为 null、前端显示 initial 色块。 */
@Data
public class WallSlotVO {
    private int slotIndex;
    private Long employeeId;
    private String name;
    private String deptName;
    /** 仅审核通过的头像才下发到公网大屏 */
    private String avatarUrl;
    /** 姓名首字，无头像时前端显示用 */
    private String initial;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime checkedAt;
}
