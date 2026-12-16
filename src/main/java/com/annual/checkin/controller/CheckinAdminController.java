package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.common.dto.CheckinResultVO;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.ManualCheckinService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 后台/工作人员补签：两条路径共用逻辑，均需 remark。 */
@RestController
@RequiredArgsConstructor
public class CheckinAdminController {

    private final ManualCheckinService manualCheckinService;
    private final AuthService authService;

    @PostMapping("/api/admin/checkins/manual")
    public Result<CheckinResultVO> adminManual(@RequestBody Map<String, Object> body,
                                               HttpServletRequest http) {
        authService.requireAdminOrStaff();
        return Result.ok(doManual(body, http));
    }

    @PostMapping("/api/staff/manual-checkin")
    public Result<CheckinResultVO> staffManual(@RequestBody Map<String, Object> body,
                                               HttpServletRequest http) {
        authService.requireAdminOrStaff();
        return Result.ok(doManual(body, http));
    }

    private CheckinResultVO doManual(Map<String, Object> body, HttpServletRequest http) {
        Object eid = body.get("employeeId");
        Long employeeId = eid == null ? null : Long.parseLong(eid.toString());
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        return manualCheckinService.manualCheckin(authService.currentEventId(), employeeId, remark, http.getRemoteAddr());
    }
}
