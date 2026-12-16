package com.annual.checkin.common.vo;

import lombok.Data;

/** 校验方式分布：定位 / 动态码 / 人工补签。 */
@Data
public class VerifyMethodVO {
    private long geo;
    private long code;
    private long manual;
}
