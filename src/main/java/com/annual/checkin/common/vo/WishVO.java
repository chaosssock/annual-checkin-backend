package com.annual.checkin.common.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 大屏祝福语（已审核通过）。 */
@Data
public class WishVO {
    private Long id;
    private Long employeeId;
    private String name;
    private String deptName;
    private String content;
    private String status;
    private String rejectReason;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'+08:00'")
    private LocalDateTime reviewedAt;
}
