package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.common.vo.StaffVerifyVO;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.StaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 工作人员端（role=staff 或 admin）：核验码校验、员工搜索。 */
@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;
    private final AuthService authService;

    @GetMapping("/verify")
    public Result<StaffVerifyVO> verify(@RequestParam String code) {
        authService.requireAdminOrStaff();
        return Result.ok(staffService.verify(authService.currentEventId(), code));
    }

    @GetMapping("/search")
    public Result<List<StaffVerifyVO>> search(@RequestParam String keyword) {
        authService.requireAdminOrStaff();
        return Result.ok(staffService.search(authService.currentEventId(), keyword));
    }
}
