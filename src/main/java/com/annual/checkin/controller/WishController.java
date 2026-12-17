package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.Event;
import com.annual.checkin.entity.Wish;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.WishService;
import com.annual.checkin.util.TimeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/** 员工端祝福语。 */
@RestController
@RequestMapping("/api/wishes")
@RequiredArgsConstructor
public class WishController {

    private final WishService wishService;
    private final AuthService authService;
    private final EventMapper eventMapper;

    @GetMapping("/me")
    public Result<Map<String, Object>> myWish() {
        Employee emp = authService.currentEmployee();
        Wish wish = wishService.mine(currentEventId(), emp.getId());
        if (wish == null) {
            return Result.ok(null);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("content", wish.getContent());
        data.put("status", wish.getStatus());
        data.put("rejectReason", wish.getRejectReason());
        data.put("createdAt", TimeUtil.iso(wish.getCreatedAt()));
        return Result.ok(data);
    }

    @PutMapping("/me")
    public Result<Map<String, Object>> submit(@RequestBody Map<String, Object> body) {
        Employee emp = authService.currentEmployee();
        Object raw = body == null ? null : body.get("content");
        String status = wishService.submit(currentEventId(), emp.getId(), raw == null ? null : raw.toString());
        return Result.ok(Map.of("status", status));
    }

    private Long currentEventId() {
        Event e = eventMapper.selectOne(Wrappers.<Event>lambdaQuery()
                .orderByAsc(Event::getId).last("LIMIT 1"));
        if (e == null) {
            throw new IllegalStateException("未配置活动");
        }
        return e.getId();
    }
}
