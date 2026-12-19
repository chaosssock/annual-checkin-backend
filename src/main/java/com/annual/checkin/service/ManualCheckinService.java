package com.annual.checkin.service;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.dto.CheckinResultVO;
import com.annual.checkin.entity.Checkin;
import com.annual.checkin.entity.Department;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.event.ScreenEvent;
import com.annual.checkin.mapper.CheckinMapper;
import com.annual.checkin.mapper.DepartmentMapper;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.util.TimeUtil;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/** 手动补签：admin / staff 共用逻辑，remark 必填，幂等，写审计与大屏事件。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ManualCheckinService {

    private final CheckinMapper checkinMapper;
    private final EmployeeMapper employeeMapper;
    private final DepartmentMapper departmentMapper;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(rollbackFor = Exception.class)
    public CheckinResultVO manualCheckin(Long eventId, Long employeeId, String remark, String ip) {
        if (employeeId == null) throw new BizException(ErrorCode.PARAM_ERROR, "employeeId 必填");
        if (remark == null || remark.isBlank()) throw new BizException(ErrorCode.PARAM_ERROR, "补签备注必填");
        remark = remark.trim();
        if (remark.length() > 255) remark = remark.substring(0, 255);

        Employee emp = employeeMapper.selectById(employeeId);
        if (emp == null || !eventId.equals(emp.getEventId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "员工不存在");
        }

        // 已签到 → 幂等返回原记录，不覆盖
        Checkin existing = checkinMapper.selectByEmployee(eventId, employeeId);
        if (existing != null) {
            auditService.record("MANUAL_CHECKIN_SKIP", emp.getEmpNo(), Map.of("reason", "already", "remark", remark), ip);
            return new CheckinResultVO(true, existing.getCheckedAt(), existing.getVerifyMethod());
        }

        LocalDateTime now = LocalDateTime.now();
        Object loginId = StpUtil.getLoginIdDefaultNull();
        Long operatorId = loginId == null ? null : Long.parseLong(loginId.toString());

        Checkin row = new Checkin();
        row.setEventId(eventId);
        row.setEmployeeId(employeeId);
        row.setCheckedAt(now);
        row.setSource("manual");
        row.setVerifyMethod("manual");
        row.setOperatorId(operatorId);
        row.setRemark(remark);
        row.setIp(ip);
        // 写入前已确认 existing == null，即本次不是重复补签。
        // 不能用 insertIdempotent 返回值判断（MySQL JDBC 默认 useAffectedRows=false，
        // ON DUPLICATE KEY UPDATE 重复时也返回 1，H2 返回 0，跨库不一致）；
        // 也不宜用时间戳比较（H2 存库会截断纳秒精度）。写入前的 existing 检查是幂等主判据。
        checkinMapper.insertIdempotent(row);
        Checkin saved = checkinMapper.selectByEmployee(eventId, employeeId);
        boolean already = false;

        if (!already) {
            String deptName = null;
            if (emp.getDeptId() != null) {
                Department d = departmentMapper.selectById(emp.getDeptId());
                if (d != null) deptName = d.getName();
            }
            eventPublisher.publishEvent(new ScreenEvent(this, "checkin", Map.of(
                    "employeeId", emp.getId(),
                    "name", emp.getName(),
                    "deptName", deptName == null ? "" : deptName,
                    "verifyMethod", "manual",
                    "checkedAt", TimeUtil.iso(now))));
        }
        auditService.record("MANUAL_CHECKIN", emp.getEmpNo(),
                Map.of("employeeId", employeeId, "remark", remark, "already", already), ip);

        return new CheckinResultVO(already,
                saved != null ? saved.getCheckedAt() : now,
                saved != null ? saved.getVerifyMethod() : "manual");
    }
}
