package com.annual.checkin.service;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.RateLimiter;
import com.annual.checkin.common.dto.AdminLoginRequest;
import com.annual.checkin.common.dto.EmployeeBriefVO;
import com.annual.checkin.common.dto.LoginRequest;
import com.annual.checkin.common.dto.LoginVO;
import com.annual.checkin.entity.Admin;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.mapper.AdminMapper;
import com.annual.checkin.mapper.DepartmentMapper;
import com.annual.checkin.mapper.EmployeeMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final EmployeeMapper employeeMapper;
    private final AdminMapper adminMapper;
    private final DepartmentMapper departmentMapper;
    private final RateLimiter rateLimiter;

    @Value("${app.rate-limit.login-max-per-minute:10}")
    private int loginMaxPerMinute;

    /** 当前活动 ID（单场次场景取第一条）。 */
    public Long currentEventId() {
        // AUTH 场景简单取最小 event_id；多场次时后续改为按配置选择
        List<Employee> any = employeeMapper.selectList(Wrappers.<Employee>lambdaQuery()
                .select(Employee::getEventId).last("LIMIT 1"));
        return any.isEmpty() ? 1L : any.get(0).getEventId();
    }

    /**
     * 员工登录：工号 + 姓名双向匹配，防枚举。
     * 统一错误提示，不透露是工号错还是姓名错。
     */
    public LoginVO employeeLogin(LoginRequest req, String ip) {
        if (!rateLimiter.allow("login:emp:" + ip, loginMaxPerMinute, 60)) {
            throw new BizException(ErrorCode.RATE_LIMIT);
        }
        Long eventId = currentEventId();
        Employee emp = employeeMapper.selectForLogin(eventId, req.empNo(), req.name());
        if (emp == null) {
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        StpUtil.login(emp.getId(), "emp");
        StpUtil.getSession().set("role", "emp");
        return new LoginVO(StpUtil.getTokenValue(), toBrief(emp));
    }

    /** 管理员 / 工作人员登录。 */
    public String adminLogin(AdminLoginRequest req, String ip) {
        if (!rateLimiter.allow("login:admin:" + ip, 5, 60)) {
            throw new BizException(ErrorCode.RATE_LIMIT);
        }
        Admin admin = adminMapper.selectByUsername(req.username());
        if (admin == null || !verifyPassword(req.password(), admin.getPasswordHash())) {
            throw new BizException(ErrorCode.WRONG_PASSWORD);
        }
        if (!Boolean.TRUE.equals(admin.getEnabled())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        StpUtil.login(admin.getId(), "admin");
        StpUtil.getSession().set("role", admin.getRole());
        return StpUtil.getTokenValue();
    }

    /**
     * 后台接口鉴权：仅 admin / staff 可访问。员工登录无 role，会被拒绝。
     * 供统计、名单、导出等后台接口共用。
     *
     * @return 当前登录者的角色字符串
     */
    public String requireAdminOrStaff() {
        StpUtil.checkLogin();
        Object role = StpUtil.getSession().get("role");
        // 员工端 session 标记为 emp，不允许访问后台接口
        if (!"admin".equals(role) && !"staff".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return role.toString();
    }

    /** 仅 admin 可访问（导出完整手机号、审核等敏感操作）。 */
    public String requireAdmin() {
        String role = requireAdminOrStaff();
        if (!"admin".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return role;
    }

    /** 当前登录员工信息。 */
    public Employee currentEmployee() {
        Object id = StpUtil.getLoginIdDefaultNull();
        if (id == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        Employee emp = employeeMapper.selectById(Long.parseLong(id.toString()));
        if (emp == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return emp;
    }

    public EmployeeBriefVO toBrief(Employee emp) {
        String deptName = null;
        if (emp.getDeptId() != null) {
            deptName = departmentMapper.selectById(emp.getDeptId()).getName();
        }
        return new EmployeeBriefVO(
                emp.getId(), emp.getEmpNo(), emp.getName(), deptName,
                Boolean.TRUE.equals(emp.getIsGuest()),
                emp.getAvatarUrl(), emp.getAvatarStatus());
    }

    /** BCrypt 校验。种子数据已是真实 hash，无 dev 兜底——避免掩盖生产环境的密码配置错误。 */
    private boolean verifyPassword(String raw, String hash) {
        if (raw == null || hash == null) return false;
        return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().matches(raw, hash);
    }
}
