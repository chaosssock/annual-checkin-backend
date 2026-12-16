package com.annual.checkin.common.vo;

import lombok.Data;

/** 入场曲线的一个时间桶。bucket 为 ISO-8601 字符串。 */
@Data
public class TimelinePointVO {
    private String bucket;
    private long count;
    public TimelinePointVO() {}
    public TimelinePointVO(String bucket, long count) {
        this.bucket = bucket;
        this.count = count;
    }
}
