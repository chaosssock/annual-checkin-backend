package com.annual.checkin;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.BizException;
import com.annual.checkin.common.dto.CheckinResultVO;
import com.annual.checkin.common.vo.CheckinAdminVO;
import com.annual.checkin.common.vo.WinnerVO;
import com.annual.checkin.entity.Checkin;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.LotteryPrize;
import com.annual.checkin.entity.Wish;
import com.annual.checkin.mapper.*;
import com.annual.checkin.service.*;
import com.annual.checkin.util.AesUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 后台接口集成测试：补签幂等、审核、抽奖唯一约束、脱敏导出、AES。 */
@SpringBootTest
class AdminIntegrationTest {

    @Autowired CheckinMapper checkinMapper;
    @Autowired EmployeeMapper employeeMapper;
    @Autowired WishMapper wishMapper;
    @Autowired LotteryMapper lotteryMapper;
    @Autowired LotteryPrizeMapper prizeMapper;
    @Autowired AdminMapper2 adminMapper;
    @Autowired ManualCheckinService manualCheckinService;
    @Autowired ReviewService reviewService;
    @Autowired LotteryService lotteryService;
    @Autowired ExportService exportService;
    @Autowired AesUtil aesUtil;

    private Long eventId = 1L;

    @BeforeEach
    void setUp() {
        if (!StpUtil.isLogin()) StpUtil.login(1L, "admin");
        StpUtil.getSession().set("role", "admin");
        // 清理签到、中奖、祝福语
        checkinMapper.delete(Wrappers.lambdaQuery());
        lotteryMapper.deleteWinnersAll();
        wishMapper.delete(Wrappers.lambdaQuery());
        // 重置员工头像状态
        for (Employee e : employeeMapper.selectList(Wrappers.lambdaQuery())) {
            Employee u = new Employee();
            u.setId(e.getId());
            u.setAvatarStatus("none");
            u.setAvatarUrl(null);
            employeeMapper.updateById(u);
        }
    }

    @Test
    void 补签_幂等且写审计() {
        CheckinResultVO first = manualCheckinService.manualCheckin(eventId, 1L, "手机没电", "127.0.0.1");
        assertFalse(first.alreadyCheckedIn());
        CheckinResultVO second = manualCheckinService.manualCheckin(eventId, 1L, "重复补签", "127.0.0.1");
        assertTrue(second.alreadyCheckedIn(), "重复补签应命中幂等");
        assertEquals(first.checkedAt(), second.checkedAt(), "重复补签返回原签到时间");
        Checkin c = checkinMapper.selectByEmployee(eventId, 1L);
        assertEquals("manual", c.getVerifyMethod());
        assertEquals("手机没电", c.getRemark(), "幂等不得覆盖原备注");
    }

    @Test
    void 补签_缺备注被拒() {
        BizException ex = assertThrows(BizException.class,
                () -> manualCheckinService.manualCheckin(eventId, 1L, "  ", "127.0.0.1"));
        assertEquals(40001, ex.getCode());
    }

    @Test
    void 头像审核_通过后状态更新() {
        Employee e = employeeMapper.selectById(2L);
        Employee up = new Employee();
        up.setId(2L);
        up.setAvatarStatus("pending");
        up.setAvatarUrl("/avatars/test.jpg");
        employeeMapper.updateById(up);

        reviewService.reviewAvatar(eventId, 2L, "approve", null, "127.0.0.1");
        assertEquals("approved", employeeMapper.selectById(2L).getAvatarStatus());

        reviewService.reviewAvatar(eventId, 2L, "reject", "不合规", "127.0.0.1");
        Employee rejected = employeeMapper.selectById(2L);
        assertEquals("rejected", rejected.getAvatarStatus());
        assertEquals("不合规", rejected.getAvatarRejectReason());
    }

    @Test
    void 祝福语审核_通过后进入大屏列表() {
        Wish w = new Wish();
        w.setEventId(eventId);
        w.setEmployeeId(1L);
        w.setContent("新年快乐，龙年大吉！");
        w.setStatus("pending");
        wishMapper.insert(w);

        reviewService.reviewWish(eventId, w.getId(), "approve", null, "127.0.0.1");
        assertEquals("approved", wishMapper.selectById(w.getId()).getStatus());
    }

    @Test
    void 抽奖_唯一索引保证每人限中一次() {
        // 保证 3 名内部员工已签到
        for (long id = 1; id <= 3; id++) {
            Employee emp = employeeMapper.selectById(id);
            if (checkinMapper.selectByEmployee(eventId, id) == null) {
                Checkin c = new Checkin();
                c.setEventId(eventId);
                c.setEmployeeId(id);
                c.setVerifyMethod("geo");
                checkinMapper.insert(c);
            }
        }
        LotteryPrize prize = prizeMapper.selectById(1L); // 特等奖 quota=1
        var r1 = lotteryService.draw(eventId, prize.getId(), "127.0.0.1");
        assertEquals(1, r1.getWinners().size());
        assertEquals(0, r1.getRemainingQuota());
        BizException ex = assertThrows(BizException.class,
                () -> lotteryService.draw(eventId, prize.getId(), "127.0.0.1"));
        assertEquals(40023, ex.getCode(), "名额用完应拒绝");

        // 一等奖 quota=3，但候选池只剩 2 人（特等奖已占用 1 人）
        var r2 = lotteryService.draw(eventId, 2L, "127.0.0.1");
        assertEquals(2, r2.getWinners().size(), "候选池剩 2 人，一等奖只能抽 2 人");
        var allWinners = lotteryMapper.allWinners(eventId, null);
        assertEquals(3, allWinners.size(), "总中奖=特等奖1+一等奖2");
        long distinctPeople = allWinners.stream().map(WinnerVO::getEmployeeId).distinct().count();
        assertEquals(3, distinctPeople, "每人限中一次：3 条记录对应 3 个不同的人");
    }

    @Test
    void 导出_脱敏与完整手机号() {
        byte[] masked = exportService.exportCheckins(eventId, true);
        byte[] full = exportService.exportCheckins(eventId, false);
        assertTrue(masked.length > 0 && full.length > 0, "导出应产生 xlsx 字节");
    }

    @Test
    void AES_手机号加解密往返() {
        String phone = "13812345678";
        String cipher = aesUtil.encrypt(phone);
        assertNotEquals(phone, cipher);
        assertEquals(phone, aesUtil.decrypt(cipher));
        assertEquals("138****5678", AesUtil.mask(phone));
        assertEquals(null, aesUtil.decrypt("not-a-base64-cipher"));
    }

    @Test
    void 后台查询_名单与签到分页() {
        Checkin c = new Checkin();
        c.setEventId(eventId);
        c.setEmployeeId(1L);
        c.setVerifyMethod("geo");
        checkinMapper.insert(c);
        assertEquals(1L, adminMapper.countCheckins(eventId, null, null, null, null));
        List<CheckinAdminVO> rows = adminMapper.listCheckins(eventId, null, null, null, null, 0, 20);
        assertEquals(1, rows.size());
        assertEquals("E10001", rows.get(0).getEmpNo());
        long checkedInCount = adminMapper.countEmployees(eventId, null, null, null, true);
        assertEquals(1L, checkedInCount, "当前应有 1 名内部员工已签到");
    }
}
