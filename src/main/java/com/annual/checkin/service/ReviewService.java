package com.annual.checkin.service;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.SensitiveWord;
import com.annual.checkin.entity.Wish;
import com.annual.checkin.event.ScreenEvent;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.mapper.SensitiveWordMapper;
import com.annual.checkin.mapper.WishMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** 审核：头像 / 祝福语 / 敏感词。审核通过后发布大屏事件点亮。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final EmployeeMapper employeeMapper;
    private final WishMapper wishMapper;
    private final SensitiveWordMapper sensitiveWordMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    /** 头像审核。action: approve / reject。 */
    @Transactional(rollbackFor = Exception.class)
    public void reviewAvatar(Long eventId, Long employeeId, String action, String reason, String ip) {
        if (!"approve".equals(action) && !"reject".equals(action)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "action 仅支持 approve / reject");
        }
        Employee emp = employeeMapper.selectById(employeeId);
        if (emp == null || !eventId.equals(emp.getEventId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "员工不存在");
        }
        if ("pending".equals(emp.getAvatarStatus()) == false &&
            !"approved".equals(emp.getAvatarStatus()) && !"rejected".equals(emp.getAvatarStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "该员工未上传头像");
        }

        Long reviewer = currentAdminId();
        Employee update = new Employee();
        update.setId(employeeId);
        update.setAvatarStatus("approve".equals(action) ? "approved" : "rejected");
        update.setAvatarRejectReason("reject".equals(action) ? safeTrim(reason, 128) : null);
        update.setAvatarReviewedBy(reviewer);
        update.setAvatarReviewedAt(LocalDateTime.now());
        employeeMapper.updateById(update);

        if ("approve".equals(action)) {
            eventPublisher.publishEvent(new ScreenEvent(this, "avatar", Map.of(
                    "employeeId", employeeId, "name", emp.getName(), "avatarUrl", emp.getAvatarUrl() == null ? "" : emp.getAvatarUrl())));
        }
        auditService.record("AVATAR_REVIEW", emp.getEmpNo(),
                map("action", action, "reason", reason), ip);
    }

    /** 批量通过头像。返回通过数量。 */
    @Transactional(rollbackFor = Exception.class)
    public int batchApproveAvatars(Long eventId, List<Long> employeeIds, String ip) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "employeeIds 不能为空");
        }
        Long reviewer = currentAdminId();
        int approved = 0;
        for (Long id : employeeIds) {
            Employee emp = employeeMapper.selectById(id);
            if (emp == null || !eventId.equals(emp.getEventId()) || emp.getAvatarUrl() == null) continue;
            Employee update = new Employee();
            update.setId(id);
            update.setAvatarStatus("approved");
            update.setAvatarRejectReason(null);
            update.setAvatarReviewedBy(reviewer);
            update.setAvatarReviewedAt(LocalDateTime.now());
            employeeMapper.updateById(update);
            eventPublisher.publishEvent(new ScreenEvent(this, "avatar", Map.of(
                    "employeeId", id, "name", emp.getName(), "avatarUrl", emp.getAvatarUrl())));
            approved++;
        }
        auditService.record("AVATAR_BATCH_APPROVE", "avatars", Map.of("count", approved), ip);
        return approved;
    }

    /** 祝福语审核。 */
    @Transactional(rollbackFor = Exception.class)
    public void reviewWish(Long eventId, Long wishId, String action, String reason, String ip) {
        if (!"approve".equals(action) && !"reject".equals(action)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "action 仅支持 approve / reject");
        }
        Wish wish = wishMapper.selectById(wishId);
        if (wish == null || !eventId.equals(wish.getEventId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "祝福语不存在");
        }
        Wish update = new Wish();
        update.setId(wishId);
        update.setStatus("approve".equals(action) ? "approved" : "rejected");
        update.setRejectReason("reject".equals(action) ? safeTrim(reason, 128) : null);
        update.setReviewedBy(currentAdminId());
        update.setReviewedAt(LocalDateTime.now());
        wishMapper.updateById(update);

        if ("approve".equals(action)) {
            Employee emp = employeeMapper.selectById(wish.getEmployeeId());
            eventPublisher.publishEvent(new ScreenEvent(this, "wish", Map.of(
                    "id", wishId, "name", emp == null ? "" : emp.getName(), "content", wish.getContent())));
        }
        auditService.record("WISH_REVIEW", "wish:" + wishId, map("action", action, "reason", reason), ip);
    }

    /** 敏感词列表（只返回启用）。 */
    public List<SensitiveWord> sensitiveWords() {
        return sensitiveWordMapper.selectList(Wrappers.<SensitiveWord>lambdaQuery()
                .eq(SensitiveWord::getEnabled, true).orderByAsc(SensitiveWord::getId));
    }

    /** 新增敏感词（含敏感词过滤自检：命中已有词则拒绝）。 */
    public void addSensitiveWord(String word, String ip) {
        if (word == null || word.isBlank()) throw new BizException(ErrorCode.PARAM_ERROR, "敏感词不能为空");
        word = word.trim();
        if (word.length() > 64) word = word.substring(0, 64);
        Long exists = sensitiveWordMapper.selectCount(Wrappers.<SensitiveWord>lambdaQuery()
                .eq(SensitiveWord::getWord, word));
        if (exists != null && exists > 0) {
            // 幂等：已存在直接返回
            return;
        }
        SensitiveWord sw = new SensitiveWord();
        sw.setWord(word);
        sw.setEnabled(true);
        sensitiveWordMapper.insert(sw);
        auditService.record("SENSITIVE_WORD_ADD", word, null, ip);
    }

    public void deleteSensitiveWord(Long id, String ip) {
        SensitiveWord sw = sensitiveWordMapper.selectById(id);
        if (sw == null) throw new BizException(ErrorCode.PARAM_ERROR, "敏感词不存在");
        SensitiveWord update = new SensitiveWord();
        update.setId(id);
        update.setEnabled(false);
        sensitiveWordMapper.updateById(update);
        auditService.record("SENSITIVE_WORD_DELETE", sw.getWord(), null, ip);
    }

    /** 供发布祝福语时调用的 DFA 过滤：命中任一启用敏感词返回 true。 */
    public boolean containsSensitive(String content) {
        if (content == null || content.isBlank()) return false;
        for (SensitiveWord sw : sensitiveWords()) {
            if (content.contains(sw.getWord())) return true;
        }
        return false;
    }

    private Long currentAdminId() {
        Object id = StpUtil.getLoginIdDefaultNull();
        return id == null ? null : Long.parseLong(id.toString());
    }

    private static String safeTrim(String s, int max) {
        if (s == null) return null;
        s = s.trim();
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** null 安全的 Map（Map.of 不接受 null）。 */
    private static Map<String, Object> map(String k1, Object v1, String k2, Object v2) {
        Map<String, Object> m = new HashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        return m;
    }
}
