package com.annual.checkin.common.dto;

public record LoginVO(
        String token,
        EmployeeBriefVO employee
) {}
