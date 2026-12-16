package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/** 后台签到记录条目。 */
@Data
public class CheckinAdminVO {
    private Long checkinId;
    private String empNo;
    private String name;
    private String deptName;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime checkedAt;
    private String source;
    private String verifyMethod;
    private Integer geoDistanceM;
    private String operatorName;
    private String remark;
    private Boolean isGuest;
    private String phoneLast4;
    @JsonIgnore
    private byte[] phoneEncrypted;
}
