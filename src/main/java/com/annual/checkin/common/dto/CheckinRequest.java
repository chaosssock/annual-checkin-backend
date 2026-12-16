package com.annual.checkin.common.dto;

/** 签到请求。定位与动态码二选一（服务端判定）。 */
public record CheckinRequest(
        Double lat,
        Double lng,
        Double accuracy,
        String dynamicCode
) {}
