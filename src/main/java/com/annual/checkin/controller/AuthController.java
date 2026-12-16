package com.annual.checkin.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.Result;
import com.annual.checkin.common.dto.AdminLoginRequest;
import com.annual.checkin.common.dto.LoginRequest;
import com.annual.checkin.common.dto.LoginVO;
import com.annual.checkin.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return Result.ok(authService.employeeLogin(req, http.getRemoteAddr()));
    }

    @PostMapping("/admin/login")
    public Result<Map<String, Object>> adminLogin(@Valid @RequestBody AdminLoginRequest req,
                                                  HttpServletRequest http) {
        String token = authService.adminLogin(req, http.getRemoteAddr());
        Object role = StpUtil.getSession().get("role");
        return Result.ok(Map.of("token", token, "role", role == null ? "admin" : role));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        StpUtil.logout();
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<?> me() {
        return Result.ok(authService.toBrief(authService.currentEmployee()));
    }
}
