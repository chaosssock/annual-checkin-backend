package com.annual.checkin.service;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.dto.CheckinRequest;
import com.annual.checkin.common.dto.CheckinResultVO;
import com.annual.checkin.entity.Checkin;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.Event;
import com.annual.checkin.event.ScreenEvent;
import com.annual.checkin.mapper.CheckinMapper;
import com.annual.checkin.mapper.DepartmentMapper;
import com.annual.checkin.util.DynamicCodeUtil;
import com.annual.checkin.util.GeoUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 签到核心服务。
 *
 * 幂等保证：MySQL/H2 唯一索引 uk_event_employee + INSERT ... ON DUPLICATE KEY UPDATE id=id。
 * 严禁在此加 Redis 分布式锁 —— 锁不保证持久化，崩溃会导致该员工永久无法签到。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinService {

    private final CheckinMapper checkinMapper;
    private final DepartmentMapper departmentMapper;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 提交签到。
     *
     * @return 幂等结果：无论首次还是重复，都返回统一结构
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckinResultVO checkin(Employee emp, Event event, CheckinRequest req, HttpServletRequest http) {
        // 1. 时间窗校验
        LocalDateTime now = LocalDateTime.now();
        if (event.getCheckinOpenAt() != null && now.isBefore(event.getCheckinOpenAt())
                || event.getCheckinCloseAt() != null && now.isAfter(event.getCheckinCloseAt())) {
            throw new BizException(ErrorCode.NOT_IN_TIME_WINDOW);
        }

        // 2. 判定校验方式：定位优先，否则动态码
        String verifyMethod;
        Integer distance = null;
        Integer accuracy = null;

        boolean hasGeo = req.lat() != null && req.lng() != null;
        if (hasGeo) {
            accuracy = req.accuracy() == null ? 0 : req.accuracy().intValue();
            boolean ok = GeoUtil.inRange(
                    req.lat(), req.lng(), req.accuracy() == null ? 0 : req.accuracy(),
                    event.getVenueLat().doubleValue(), event.getVenueLng().doubleValue(),
                    event.getGeoRadiusM(), event.getGeoAccuracyLimitM());
            if (ok) {
                verifyMethod = "geo";
                distance = (int) Math.round(GeoUtil.distance(
                        req.lat(), req.lng(),
                        event.getVenueLat().doubleValue(), event.getVenueLng().doubleValue()));
            } else {
                // 定位不可信 → 必须动态码
                verifyMethod = requireDynamicCode(event, req);
            }
        } else {
            verifyMethod = requireDynamicCode(event, req);
        }

        // 3. 幂等写入（唯一索引是唯一来源）
        //    不能用 insertIdempotent 的返回值判断重复：MySQL JDBC 默认 useAffectedRows=false，
        //    ON DUPLICATE KEY UPDATE 时返回"匹配行数"=1（H2 返回 0），跨库不一致。
        //    改以写入前是否已存在为准，与驱动无关。
        boolean already = checkinMapper.selectByEmployee(event.getId(), emp.getId()) != null;
        Checkin row = new Checkin();
        row.setEventId(event.getId());
        row.setEmployeeId(emp.getId());
        row.setCheckedAt(now);
        row.setSource("self");
        row.setVerifyMethod(verifyMethod);
        row.setGeoDistanceM(distance);
        row.setGeoAccuracyM(accuracy);
        row.setIp(clientIp(http));
        row.setUserAgent(http == null ? null : trim(http.getHeader("User-Agent"), 255));

        int inserted = checkinMapper.insertIdempotent(row);

        // 4. 统一返回：重复提交返回原签到时间，不报错
        Checkin saved = checkinMapper.selectByEmployee(event.getId(), emp.getId());
        if (inserted == 0) {
            // 并发下唯一索引兜底：写入前查不到、但被并发请求抢先写入
            already = true;
        }

        // 5. 仅首次签到广播到大屏；重复提交不重复推送。
        //    事件在事务内发布，由 ScreenEventListener 在 AFTER_COMMIT 阶段推送，回滚不会误推。
        if (!already) {
            String deptName = null;
            if (emp.getDeptId() != null) {
                var dept = departmentMapper.selectById(emp.getDeptId());
                if (dept != null) deptName = dept.getName();
            }
            Map<String, Object> payload = Map.of(
                    "employeeId", emp.getId(),
                    "name", emp.getName(),
                    "deptName", deptName == null ? "" : deptName,
                    "verifyMethod", verifyMethod,
                    "checkedAt", com.annual.checkin.util.TimeUtil.iso(now));
            eventPublisher.publishEvent(new ScreenEvent(this, "checkin", payload));
        }

        return new CheckinResultVO(
                already,
                saved != null ? saved.getCheckedAt() : now,
                saved != null ? saved.getVerifyMethod() : verifyMethod);
    }

    /** 查询签到状态（未签到返回 alreadyCheckedIn=false, checkedAt=null）。 */
    public CheckinResultVO status(Long eventId, Long employeeId) {
        Checkin c = checkinMapper.selectByEmployee(eventId, employeeId);
        if (c == null) {
            return new CheckinResultVO(false, null, null);
        }
        return new CheckinResultVO(true, c.getCheckedAt(), c.getVerifyMethod());
    }

    private String requireDynamicCode(Event event, CheckinRequest req) {
        if (!Boolean.TRUE.equals(event.getDynamicCodeEnabled())) {
            throw new BizException(ErrorCode.NEED_DYNAMIC_CODE, "动态码已关闭，请联系工作人员");
        }
        if (req.dynamicCode() == null) {
            throw new BizException(ErrorCode.NEED_DYNAMIC_CODE);
        }
        boolean ok = DynamicCodeUtil.verify(
                event.getDynamicCodeSecret(),
                event.getDynamicCodePeriodSec(),
                System.currentTimeMillis(),
                req.dynamicCode());
        if (!ok) {
            throw new BizException(ErrorCode.BAD_DYNAMIC_CODE);
        }
        return "code";
    }

    private String clientIp(HttpServletRequest http) {
        if (http == null) return null;
        String ip = http.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) return trim(ip.split(",")[0].trim(), 45);
        return trim(http.getRemoteAddr(), 45);
    }

    private String trim(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
