package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.AvatarService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/** 员工端头像：上传（待审核）、撤销。 */
@RestController
@RequestMapping("/api/avatar")
@RequiredArgsConstructor
public class AvatarController {

    private final AvatarService avatarService;
    private final AuthService authService;

    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        Employee emp = authService.currentEmployee();
        String url = avatarService.upload(emp.getId(), file);
        return Result.ok(Map.of("avatarUrl", url, "avatarStatus", "pending"));
    }

    @DeleteMapping
    public Result<Void> revoke() {
        Employee emp = authService.currentEmployee();
        avatarService.revoke(emp.getId());
        return Result.ok();
    }
}
