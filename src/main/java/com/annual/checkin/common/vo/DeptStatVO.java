package com.annual.checkin.common.vo;

import lombok.Data;

/** 部门实到率。大屏与后台共用。 */
@Data
public class DeptStatVO {
    private Long deptId;
    private String name;
    private long expected;
    private long arrived;
    private double rate;
    private int sortOrder;
}
