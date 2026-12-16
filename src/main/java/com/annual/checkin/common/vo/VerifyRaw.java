package com.annual.checkin.common.vo;

import lombok.Data;

/** 校验方式计数字典项。 */
@Data
public class VerifyRaw {
    private String verifyMethod;
    private long cnt;
}
