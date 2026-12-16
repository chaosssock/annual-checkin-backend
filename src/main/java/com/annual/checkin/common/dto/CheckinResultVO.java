package com.annual.checkin.common.dto;

import java.time.LocalDateTime;

public record CheckinResultVO(
        boolean alreadyCheckedIn,
        LocalDateTime checkedAt,
        String verifyMethod
) {}
