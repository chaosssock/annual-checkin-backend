package com.annual.checkin.common.dto;

public record EmployeeBriefVO(
        Long employeeId,
        String empNo,
        String name,
        String deptName,
        boolean isGuest,
        String avatarUrl,
        String avatarStatus
) {}
