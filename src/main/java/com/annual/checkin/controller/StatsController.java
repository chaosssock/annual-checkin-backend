package com.annual.checkin.controller;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.Result;
import com.annual.checkin.common.vo.DeptStatVO;
import com.annual.checkin.common.vo.OverviewVO;
import com.annual.checkin.common.vo.TimelinePointVO;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 后台统计接口（admin / staff 均可读）。 */
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;
    private final AuthService authService;

    @GetMapping("/overview")
    public Result<OverviewVO> overview() {
        authService.requireAdminOrStaff();
        return Result.ok(statsService.overview(authService.currentEventId()));
    }

    @GetMapping("/departments")
    public Result<List<DeptStatVO>> departments() {
        authService.requireAdminOrStaff();
        return Result.ok(statsService.departments(authService.currentEventId()));
    }

    @GetMapping("/timeline")
    public Result<List<TimelinePointVO>> timeline(
            @RequestParam(name = "bucketMinutes", defaultValue = "5") int bucketMinutes) {
        authService.requireAdminOrStaff();
        if (bucketMinutes != 1 && bucketMinutes != 5
                && bucketMinutes != 10 && bucketMinutes != 30) {
            throw new BizException(ErrorCode.PARAM_ERROR, "bucketMinutes 仅支持 1/5/10/30");
        }
        return Result.ok(statsService.timeline(authService.currentEventId(), bucketMinutes));
    }
}
