package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 后台员工名单 / 未签到名单条目。 */
@Data
public class EmployeeAdminVO {
    private Long employeeId;
    private String empNo;
    private String name;
    private String deptName;
    private String phoneLast4;
    private Boolean isGuest;
    private String avatarStatus;
    private String avatarUrl;
    private Boolean checkedIn;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime checkedAt;

    /** 手机号密文（VARBINARY），仅导出时内部使用，不序列化给前端。 */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private byte[] phoneEncrypted;
}
