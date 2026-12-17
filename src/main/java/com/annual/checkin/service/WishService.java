package com.annual.checkin.service;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.Event;
import com.annual.checkin.entity.Wish;
import com.annual.checkin.event.ScreenEvent;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.mapper.WishMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 员工端祝福语：每人一条、覆盖式提交、敏感词拦截、可选自动过审。 */
@Service
@RequiredArgsConstructor
public class WishService {

    private static final int MAX_LEN = 200;

    private final WishMapper wishMapper;
    private final EventMapper eventMapper;
    private final EmployeeMapper employeeMapper;
    private final ReviewService reviewService;
    private final ApplicationEventPublisher eventPublisher;

    /** 我的祝福语，未提交返回 null。 */
    public Wish mine(Long eventId, Long employeeId) {
        return wishMapper.selectMine(eventId, employeeId);
    }

    /**
     * 提交 / 覆盖祝福语。
     * 敏感词命中直接拒绝且不落库；命中自动过审配置则 approved 并广播，否则 pending 等审核。
     *
     * @return 最终状态（approved / pending）
     */
    public String submit(Long eventId, Long employeeId, String rawContent) {
        String content = rawContent == null ? null : rawContent.trim();
        if (content == null || content.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "祝福语内容不能为空");
        }
        if (content.length() > MAX_LEN) {
            throw new BizException(ErrorCode.PARAM_ERROR, "祝福语不能超过 200 字");
        }
        if (reviewService.containsSensitive(content)) {
            throw new BizException(ErrorCode.SENSITIVE_CONTENT);
        }

        Event event = eventMapper.selectById(eventId);
        boolean autoApprove = event != null && Boolean.TRUE.equals(event.getWishAutoApprove());
        String status = autoApprove ? "approved" : "pending";

        LocalDateTime now = LocalDateTime.now();
        Wish wish = new Wish();
        wish.setEventId(eventId);
        wish.setEmployeeId(employeeId);
        wish.setContent(content);
        wish.setStatus(status);
        wish.setCreatedAt(now);
        wish.setUpdatedAt(now);
        wishMapper.upsertMine(wish);

        if (autoApprove) {
            Wish saved = wishMapper.selectMine(eventId, employeeId);
            Employee emp = employeeMapper.selectById(employeeId);
            Map<String, Object> payload = new HashMap<>();
            payload.put("id", saved == null ? null : saved.getId());
            payload.put("name", emp == null ? "" : emp.getName());
            payload.put("content", content);
            eventPublisher.publishEvent(new ScreenEvent(this, "wish", payload));
        }
        return status;
    }
}
