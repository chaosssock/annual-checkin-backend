package com.annual.checkin;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.dto.CheckinRequest;
import com.annual.checkin.common.dto.CheckinResultVO;
import com.annual.checkin.common.dto.LoginRequest;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.Event;
import com.annual.checkin.mapper.CheckinMapper;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.CheckinService;
import com.annual.checkin.util.DynamicCodeUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 集成测试：真实 H2 数据库跑通核心链路。
 */
@SpringBootTest
class CheckinIntegrationTest {

    @Autowired EmployeeMapper employeeMapper;
    @Autowired EventMapper eventMapper;
    @Autowired CheckinMapper checkinMapper;
    @Autowired AuthService authService;
    @Autowired CheckinService checkinService;

    private Event event;
    private Employee emp;

    @BeforeEach
    void setUp() {
        event = eventMapper.selectOne(Wrappers.<Event>lambdaQuery().orderByAsc(Event::getId).last("LIMIT 1"));
        emp = employeeMapper.selectOne(Wrappers.<Employee>lambdaQuery().eq(Employee::getEmpNo, "E10001"));
        // 种子数据的签到窗口是晚会当天（2027-01-15），测试需覆盖当前时间
        event.setCheckinOpenAt(java.time.LocalDateTime.now().minusDays(1));
        event.setCheckinCloseAt(java.time.LocalDateTime.now().plusDays(1));
        eventMapper.updateById(event);
        // 清理签到数据，保证测试间独立
        checkinMapper.delete(Wrappers.lambdaQuery());
    }

    @Test
    void 登录_工号姓名双向匹配成功() {
        var vo = authService.employeeLogin(new LoginRequest("E10001", "  张伟  "), "127.0.0.1");
        assertNotNull(vo.token());
        assertEquals("张伟", vo.employee().name());
        assertEquals("研发部", vo.employee().deptName());
    }

    @Test
    void 登录_姓名不匹配统一报错_不透露字段() {
        BizException ex = assertThrows(BizException.class,
                () -> authService.employeeLogin(new LoginRequest("E10001", "李四"), "127.0.0.2"));
        assertEquals(40010, ex.getCode());
        assertEquals("工号或姓名不正确", ex.getMessage());
    }

    @Test
    void 登录_工号不存在同样报错() {
        BizException ex = assertThrows(BizException.class,
                () -> authService.employeeLogin(new LoginRequest("E99999", "张伟"), "127.0.0.3"));
        assertEquals(40010, ex.getCode());
        assertEquals("工号或姓名不正确", ex.getMessage());
    }

    @Test
    void 登录_限流生效() {
        // 同一 IP 连续 11 次（上限 10/分钟）
        assertThrows(BizException.class, () -> {
            for (int i = 0; i < 11; i++) {
                authService.employeeLogin(new LoginRequest("E10001", "张伟"), "10.0.0.99");
            }
        });
    }

    @Test
    void 签到_定位通过_无感签到() {
        CheckinRequest req = new CheckinRequest(31.230416, 121.473701, 30.0, null);
        CheckinResultVO r = checkinService.checkin(emp, event, req, new MockHttpServletRequest());
        assertFalse(r.alreadyCheckedIn());
        assertEquals("geo", r.verifyMethod());
        assertNotNull(r.checkedAt());
    }

    @Test
    void 签到_场外必须用动态码() {
        CheckinRequest noCode = new CheckinRequest(31.275332, 121.473701, 30.0, null);
        BizException ex = assertThrows(BizException.class,
                () -> checkinService.checkin(emp, event, noCode, new MockHttpServletRequest()));
        assertEquals(40012, ex.getCode());
    }

    @Test
    void 签到_动态码正确通过() {
        String code = DynamicCodeUtil.generate(event.getDynamicCodeSecret(),
                event.getDynamicCodePeriodSec(), System.currentTimeMillis());
        CheckinRequest req = new CheckinRequest(null, null, null, code);
        CheckinResultVO r = checkinService.checkin(emp, event, req, new MockHttpServletRequest());
        assertFalse(r.alreadyCheckedIn());
        assertEquals("code", r.verifyMethod());
    }

    @Test
    void 签到_动态码错误拒绝() {
        String wrong = "0000".equals(DynamicCodeUtil.generate(event.getDynamicCodeSecret(),
                event.getDynamicCodePeriodSec(), System.currentTimeMillis())) ? "9999" : "0000";
        CheckinRequest req = new CheckinRequest(null, null, null, wrong);
        BizException ex = assertThrows(BizException.class,
                () -> checkinService.checkin(emp, event, req, new MockHttpServletRequest()));
        assertEquals(40013, ex.getCode());
    }

    @Test
    void 签到_幂等_重复提交返回原时间不报错() {
        CheckinRequest req = new CheckinRequest(31.230416, 121.473701, 30.0, null);
        CheckinResultVO first = checkinService.checkin(emp, event, req, new MockHttpServletRequest());
        CheckinResultVO second = checkinService.checkin(emp, event, req, new MockHttpServletRequest());

        assertFalse(first.alreadyCheckedIn());
        assertTrue(second.alreadyCheckedIn(), "第二次应识别为已签到");
        assertEquals(first.checkedAt(), second.checkedAt(), "重复提交必须返回原签到时间");
    }

    @Test
    void 签到_并发幂等_只有一条记录() throws Exception {
        CheckinRequest req = new CheckinRequest(31.230416, 121.473701, 30.0, null);
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(10);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(10);

        for (int i = 0; i < 10; i++) {
            pool.submit(() -> {
                try {
                    latch.await();
                    checkinService.checkin(emp, event, req, new MockHttpServletRequest());
                } catch (Exception ignored) {
                } finally {
                    done.countDown();
                }
            });
        }
        latch.countDown();
        done.await();
        pool.shutdown();

        Long count = checkinMapper.selectCount(Wrappers.<com.annual.checkin.entity.Checkin>lambdaQuery()
                .eq(com.annual.checkin.entity.Checkin::getEventId, event.getId())
                .eq(com.annual.checkin.entity.Checkin::getEmployeeId, emp.getId()));
        assertEquals(1L, count, "并发 10 次签到只能产生 1 条记录");
    }

    @Test
    void 签到状态_未签到与已签到() {
        CheckinResultVO before = checkinService.status(event.getId(), emp.getId());
        assertFalse(before.alreadyCheckedIn());
        assertNull(before.checkedAt());

        checkinService.checkin(emp, event,
                new CheckinRequest(31.230416, 121.473701, 30.0, null), new MockHttpServletRequest());

        CheckinResultVO after = checkinService.status(event.getId(), emp.getId());
        assertTrue(after.alreadyCheckedIn());
        assertNotNull(after.checkedAt());
    }
}
