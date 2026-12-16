package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 工作人员端：核验/搜索结果。 */
@Data
public class StaffVerifyVO {
    private Long employeeId;
    private String empNo;
    private String name;
    private String deptName;
    private Boolean checkedIn;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime checkedAt;
    private String verifyMethod;
}
