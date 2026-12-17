package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.common.dto.CheckinRequest;
import com.annual.checkin.common.dto.CheckinResultVO;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.CheckinService;
import com.annual.checkin.service.StaffService;
import com.annual.checkin.util.TimeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinService checkinService;
    private final AuthService authService;
    private final StaffService staffService;
    private final EventMapper eventMapper;

    @PostMapping
    public Result<CheckinResultVO> checkin(@RequestBody CheckinRequest req, HttpServletRequest http) {
        Employee emp = authService.currentEmployee();
        Event event = currentEvent();
        return Result.ok(checkinService.checkin(emp, event, req, http));
    }

    @GetMapping("/me")
    public Result<CheckinResultVO> myStatus() {
        Employee emp = authService.currentEmployee();
        Event event = currentEvent();
        return Result.ok(checkinService.status(event.getId(), emp.getId()));
    }

    /** 我的签到核验码（供工作人员扫码核验）。/code 为口述别名，/qrcode 为契约路径。 */
    @GetMapping({"/code", "/qrcode"})
    public Result<Map<String, Object>> myVerifyCode() {
        Employee emp = authService.currentEmployee();
        Event event = currentEvent();
        StaffService.IssuedCode issued = staffService.issueWithExpiry(event.getId(), emp.getId());
        LocalDateTime expire = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(issued.expireAtMillis()), TimeUtil.ZONE);
        return Result.ok(Map.of(
                "qrContent", issued.content(),
                "expireAt", TimeUtil.iso(expire)));
    }

    private Event currentEvent() {
        Event e = eventMapper.selectOne(Wrappers.<Event>lambdaQuery().orderByAsc(Event::getId).last("LIMIT 1"));
        if (e == null) {
            throw new IllegalStateException("未配置活动");
        }
        return e;
    }
}
