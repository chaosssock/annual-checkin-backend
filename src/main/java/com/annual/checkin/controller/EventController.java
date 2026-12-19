package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.service.AuditService;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.util.TimeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 后台：活动配置（仅 admin）。与 OpenAPI /api/admin/event 对齐。 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class EventController {

    private final EventMapper eventMapper;
    private final AuthService authService;
    private final AuditService auditService;

    @GetMapping("/event")
    public Result<Map<String, Object>> get() {
        authService.requireAdmin();
        Event e = currentEvent();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("name", e.getName());
        m.put("startAt", TimeUtil.iso(e.getStartAt()));
        m.put("endAt", TimeUtil.iso(e.getEndAt()));
        m.put("checkinOpenAt", TimeUtil.iso(e.getCheckinOpenAt()));
        m.put("checkinCloseAt", TimeUtil.iso(e.getCheckinCloseAt()));
        m.put("venueLat", e.getVenueLat());
        m.put("venueLng", e.getVenueLng());
        m.put("geoRadiusM", e.getGeoRadiusM());
        m.put("geoAccuracyLimitM", e.getGeoAccuracyLimitM());
        m.put("dynamicCodeEnabled", e.getDynamicCodeEnabled());
        m.put("wishAutoApprove", e.getWishAutoApprove());
        m.put("guestCanLottery", e.getGuestCanLottery());
        return Result.ok(m);
    }

    @PutMapping("/event")
    public Result<Void> update(@RequestBody Map<String, Object> body, HttpServletRequest http) {
        authService.requireAdmin();
        Event e = currentEvent();
        Event update = new Event();
        update.setId(e.getId());

        if (body.containsKey("name")) update.setName(str(body.get("name")));
        if (body.containsKey("checkinOpenAt")) update.setCheckinOpenAt(parseTime(body.get("checkinOpenAt")));
        if (body.containsKey("checkinCloseAt")) update.setCheckinCloseAt(parseTime(body.get("checkinCloseAt")));
        if (body.containsKey("venueLat")) update.setVenueLat(decimal(body.get("venueLat")));
        if (body.containsKey("venueLng")) update.setVenueLng(decimal(body.get("venueLng")));
        if (body.containsKey("geoRadiusM")) {
            Integer v = intVal(body.get("geoRadiusM"));
            if (v != null && (v < 50 || v > 5000)) {
                throw new com.annual.checkin.common.BizException(
                        com.annual.checkin.common.ErrorCode.PARAM_ERROR, "geoRadiusM 需在 50~5000 之间");
            }
            update.setGeoRadiusM(v);
        }
        if (body.containsKey("geoAccuracyLimitM")) update.setGeoAccuracyLimitM(intVal(body.get("geoAccuracyLimitM")));
        if (body.containsKey("dynamicCodeEnabled")) update.setDynamicCodeEnabled(bool(body.get("dynamicCodeEnabled")));
        if (body.containsKey("wishAutoApprove")) update.setWishAutoApprove(bool(body.get("wishAutoApprove")));
        if (body.containsKey("guestCanLottery")) update.setGuestCanLottery(bool(body.get("guestCanLottery")));

        eventMapper.updateById(update);
        auditService.record("EVENT_UPDATE", String.valueOf(e.getId()), body, http.getRemoteAddr());
        return Result.ok();
    }

    private Event currentEvent() {
        Event e = eventMapper.selectOne(Wrappers.<Event>lambdaQuery()
                .orderByAsc(Event::getId).last("LIMIT 1"));
        if (e == null) {
            throw new com.annual.checkin.common.BizException(
                    com.annual.checkin.common.ErrorCode.SERVER_ERROR, "未配置活动");
        }
        return e;
    }

    /** ISO-8601（东八区）字符串解析为本地时间；null/空串返回 null 表示清空。 */
    private LocalDateTime parseTime(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        try {
            return OffsetDateTime.parse(o.toString()).withOffsetSameInstant(TimeUtil.ZONE).toLocalDateTime();
        } catch (Exception ex) {
            try { return LocalDateTime.parse(o.toString()); }
            catch (Exception e2) {
                throw new com.annual.checkin.common.BizException(
                        com.annual.checkin.common.ErrorCode.PARAM_ERROR, "时间格式无效：" + o);
            }
        }
    }

    private String str(Object o) { return o == null ? null : o.toString(); }
    private BigDecimal decimal(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        try { return new BigDecimal(o.toString()); }
        catch (Exception e) {
            throw new com.annual.checkin.common.BizException(
                    com.annual.checkin.common.ErrorCode.PARAM_ERROR, "数字格式无效");
        }
    }
    private Integer intVal(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.valueOf(o.toString()); }
        catch (Exception e) {
            throw new com.annual.checkin.common.BizException(
                    com.annual.checkin.common.ErrorCode.PARAM_ERROR, "整数格式无效");
        }
    }
    private Boolean bool(Object o) {
        if (o == null) return null;
        if (o instanceof Boolean b) return b;
        return Boolean.parseBoolean(o.toString());
    }
}
