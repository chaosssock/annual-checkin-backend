package com.annual.checkin.service;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.vo.StaffVerifyVO;
import com.annual.checkin.entity.Checkin;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.CheckinMapper;
import com.annual.checkin.mapper.DepartmentMapper;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.mapper.EventMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

/** 工作人员端：核验码校验 + 员工搜索。 */
@Service
@RequiredArgsConstructor
public class StaffService {

    private static final String CODE_PREFIX = "CHK:";
    /** 核验码有效期：10 分钟（按分钟时间片，容忍前后各 1 片）。 */
    private static final long SLOT_MS = 60_000L;

    private final EmployeeMapper employeeMapper;
    private final CheckinMapper checkinMapper;
    private final DepartmentMapper departmentMapper;
    private final EventMapper eventMapper;

    /** 核验码 + 到期毫秒。verify 容忍签发时间片前后各 1 片，故到第 slot+2 片起点失效。 */
    public record IssuedCode(String content, long expireAtMillis) {}

    /** 生成员工核验码（供签到成功页展示）。格式 CHK:{empNo}:{base64(hmac)}。 */
    public String issueCode(Long eventId, Long employeeId) {
        return issueWithExpiry(eventId, employeeId).content();
    }

    /** 签发核验码并给出到期时间，供员工端接口返回。 */
    public IssuedCode issueWithExpiry(Long eventId, Long employeeId) {
        Employee emp = employeeMapper.selectById(employeeId);
        if (emp == null) throw new BizException(ErrorCode.PARAM_ERROR, "员工不存在");
        long now = System.currentTimeMillis();
        long currentSlot = slot(now);
        String sig = hmac(eventId + ":" + emp.getEmpNo() + ":" + currentSlot);
        String code = CODE_PREFIX + emp.getEmpNo() + ":" + sig;
        // verify 接受 nowSlot = 签发片 ±1，因此签发片+2 的起点即为真正的失效时刻
        long expireAtMillis = (currentSlot + 2) * SLOT_MS;
        return new IssuedCode(code, expireAtMillis);
    }

    /** 核验码：查验签名（当前片 ±1），返回员工签到状态。 */
    public StaffVerifyVO verify(Long eventId, String code) {
        if (code == null || !code.startsWith(CODE_PREFIX)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "核验码格式无效");
        }
        String[] parts = code.split(":");
        if (parts.length != 3) throw new BizException(ErrorCode.PARAM_ERROR, "核验码格式无效");
        String empNo = parts[1];
        String sig = parts[2];
        long nowSlot = slot(System.currentTimeMillis());
        boolean ok = sig.equals(hmac(eventId + ":" + empNo + ":" + nowSlot))
                || sig.equals(hmac(eventId + ":" + empNo + ":" + (nowSlot - 1)))
                || sig.equals(hmac(eventId + ":" + empNo + ":" + (nowSlot + 1)));
        if (!ok) throw new BizException(ErrorCode.PARAM_ERROR, "核验码无效或已过期");

        Employee emp = employeeMapper.selectOne(Wrappers.<Employee>lambdaQuery()
                .eq(Employee::getEventId, eventId).eq(Employee::getEmpNo, empNo).last("LIMIT 1"));
        if (emp == null) throw new BizException(ErrorCode.PARAM_ERROR, "核验码对应的员工不存在");
        return toVerifyVO(eventId, emp);
    }

    /** 搜索员工（工号或姓名，最多 20 条）。 */
    public List<StaffVerifyVO> search(Long eventId, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "keyword 必填");
        }
        String k = keyword.trim();
        List<Employee> emps = employeeMapper.selectList(Wrappers.<Employee>lambdaQuery()
                .eq(Employee::getEventId, eventId)
                .and(w -> w.like(Employee::getEmpNo, k).or().like(Employee::getName, k))
                .last("LIMIT 20"));
        return emps.stream().map(e -> toVerifyVO(eventId, e)).toList();
    }

    private StaffVerifyVO toVerifyVO(Long eventId, Employee emp) {
        StaffVerifyVO vo = new StaffVerifyVO();
        vo.setEmployeeId(emp.getId());
        vo.setEmpNo(emp.getEmpNo());
        vo.setName(emp.getName());
        if (emp.getDeptId() != null) {
            var d = departmentMapper.selectById(emp.getDeptId());
            vo.setDeptName(d == null ? null : d.getName());
        }
        Checkin c = checkinMapper.selectByEmployee(eventId, emp.getId());
        vo.setCheckedIn(c != null);
        if (c != null) {
            vo.setCheckedAt(c.getCheckedAt());
            vo.setVerifyMethod(c.getVerifyMethod());
        }
        return vo;
    }

    private long slot(long millis) { return millis / SLOT_MS; }

    private String hmac(String data) {
        try {
            Event event = eventMapper.selectById(1L);
            String secret = event == null ? "staff-verify-dev-secret" : event.getDynamicCodeSecret();
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    mac.doFinal(data.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException("核验码签名失败", e);
        }
    }
}
