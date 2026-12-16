package com.annual.checkin.common.dto;

import jakarta.validation.constraints.NotBlank;

/** 员工登录请求。 */
public record LoginRequest(
        @NotBlank(message = "工号不能为空") String empNo,
        @NotBlank(message = "姓名不能为空") String name
) {}
