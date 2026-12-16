package com.annual.checkin.controller;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.PageVO;
import com.annual.checkin.common.Result;
import com.annual.checkin.entity.AuditLog;
import com.annual.checkin.entity.Event;
import com.annual.checkin.event.ScreenEvent;
import com.annual.checkin.mapper.AuditLogMapper;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.service.AuditService;
import com.annual.checkin.service.AuthService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 后台：大屏模式控制 + 审计日志查询。 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminScreenController {

    private static final List<String> MODES = List.of("main", "wall", "wish", "lottery", "curve");

    private final EventMapper eventMapper;
    private final AuditLogMapper auditLogMapper;
    private final AuthService authService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @PutMapping("/screen/mode")
    public Result<Void> setMode(@RequestBody Map<String, Object> body, HttpServletRequest http) {
        authService.requireAdmin();
        Event event = eventMapper.selectOne(Wrappers.<Event>lambdaQuery()
                .orderByAsc(Event::getId).last("LIMIT 1"));
        if (event == null) throw new BizException(ErrorCode.SERVER_ERROR, "未配置活动");

        Object modeObj = body.get("mode");
        if (modeObj != null) {
            String mode = modeObj.toString();
            if (!MODES.contains(mode)) throw new BizException(ErrorCode.PARAM_ERROR, "mode 无效");
            event.setScreenMode(mode);
        }
        Object rotate = body.get("autoRotateSec");
        if (rotate != null) {
            int sec = Integer.parseInt(rotate.toString());
            if (sec < 0) throw new BizException(ErrorCode.PARAM_ERROR, "autoRotateSec 不能为负");
            event.setScreenAutoRotateSec(sec);
        }
        Object showAvatar = body.get("showAvatar");
        if (showAvatar != null) event.setScreenShowAvatar(Boolean.parseBoolean(showAvatar.toString()));
        eventMapper.updateById(event);

        Map<String, Object> payload = Map.of(
                "mode", event.getScreenMode(),
                "autoRotateSec", event.getScreenAutoRotateSec() == null ? 0 : event.getScreenAutoRotateSec(),
                "showAvatar", !Boolean.FALSE.equals(event.getScreenShowAvatar()));
        eventPublisher.publishEvent(new ScreenEvent(this, "mode", payload));
        auditService.record("SCREEN_MODE", event.getScreenMode(), payload, http.getRemoteAddr());
        return Result.ok();
    }

    @GetMapping("/audit-logs")
    public Result<PageVO<AuditLog>> auditLogs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Long adminId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        authService.requireAdmin();
        int p = Math.max(page, 1), s = Math.min(Math.max(size, 1), 200);
        List<AuditLog> all = auditLogMapper.selectWithAdmin(
                action == null || action.isBlank() ? null : action.trim(), adminId);
        int from = Math.min((p - 1) * s, all.size());
        int to = Math.min(from + s, all.size());
        List<AuditLog> items = all.subList(from, to).stream().peek(log -> {
            if (log.getDetailJson() != null) {
                try { log.setDetail(objectMapper.readValue(log.getDetailJson(), Object.class)); }
                catch (Exception ignored) { }
            }
        }).toList();
        return Result.ok(PageVO.of(all.size(), p, s, items));
    }
}
