package com.annual.checkin.controller;

import com.annual.checkin.common.PageVO;
import com.annual.checkin.common.Result;
import com.annual.checkin.common.vo.EmployeeAdminVO;
import com.annual.checkin.common.vo.WishVO;
import com.annual.checkin.entity.SensitiveWord;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.mapper.WishMapper;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.ReviewService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 后台审核（仅 admin）：头像、祝福语、敏感词。 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;
    private final AuthService authService;
    private final EmployeeMapper employeeMapper;
    private final WishMapper wishMapper;

    @GetMapping("/avatars")
    public Result<PageVO<EmployeeAdminVO>> avatars(
            @RequestParam(defaultValue = "pending") String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        authService.requireAdmin();
        if (!List.of("pending", "approved", "rejected").contains(status)) {
            status = "pending";
        }
        int p = Math.max(page, 1), s = Math.min(Math.max(size, 1), 200);
        Long eventId = authService.currentEventId();
        List<com.annual.checkin.entity.Employee> all = employeeMapper.selectList(
                Wrappers.<com.annual.checkin.entity.Employee>lambdaQuery()
                        .eq(com.annual.checkin.entity.Employee::getEventId, eventId)
                        .eq(com.annual.checkin.entity.Employee::getAvatarStatus, status)
                        .orderByDesc(com.annual.checkin.entity.Employee::getAvatarUploadedAt));
        int from = Math.min((p - 1) * s, all.size());
        int to = Math.min(from + s, all.size());
        List<EmployeeAdminVO> items = all.subList(from, to).stream().map(e -> {
            EmployeeAdminVO vo = new EmployeeAdminVO();
            vo.setEmployeeId(e.getId());
            vo.setEmpNo(e.getEmpNo());
            vo.setName(e.getName());
            vo.setAvatarStatus(e.getAvatarStatus());
            vo.setAvatarUrl(e.getAvatarUrl());
            return vo;
        }).toList();
        return Result.ok(PageVO.of(all.size(), p, s, items));
    }

    @PostMapping("/avatars/{employeeId}/review")
    public Result<Void> reviewAvatar(@PathVariable Long employeeId,
                                     @RequestBody Map<String, Object> body, HttpServletRequest http) {
        authService.requireAdmin();
        String action = body.get("action") == null ? null : body.get("action").toString();
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        reviewService.reviewAvatar(authService.currentEventId(), employeeId, action, reason, http.getRemoteAddr());
        return Result.ok();
    }

    @PostMapping("/avatars/batch-approve")
    public Result<Map<String, Object>> batchApprove(@RequestBody Map<String, Object> body,
                                                     HttpServletRequest http) {
        authService.requireAdmin();
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("employeeIds");
        int approved = reviewService.batchApproveAvatars(authService.currentEventId(), ids, http.getRemoteAddr());
        return Result.ok(Map.of("approved", approved));
    }

    @GetMapping("/wishes")
    public Result<PageVO<WishVO>> wishes(
            @RequestParam(defaultValue = "pending") String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        authService.requireAdmin();
        int p = Math.max(page, 1), s = Math.min(Math.max(size, 1), 200);
        List<WishVO> all = wishMapper.listForReview(authService.currentEventId(), status);
        int from = Math.min((p - 1) * s, all.size());
        int to = Math.min(from + s, all.size());
        return Result.ok(PageVO.of(all.size(), p, s, all.subList(from, to)));
    }

    @PostMapping("/wishes/{id}/review")
    public Result<Void> reviewWish(@PathVariable Long id,
                                   @RequestBody Map<String, Object> body, HttpServletRequest http) {
        authService.requireAdmin();
        String action = body.get("action") == null ? null : body.get("action").toString();
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        reviewService.reviewWish(authService.currentEventId(), id, action, reason, http.getRemoteAddr());
        return Result.ok();
    }

    @GetMapping("/sensitive-words")
    public Result<List<SensitiveWord>> sensitiveWords() {
        authService.requireAdmin();
        return Result.ok(reviewService.sensitiveWords());
    }

    @PostMapping("/sensitive-words")
    public Result<Void> addSensitiveWord(@RequestBody Map<String, Object> body, HttpServletRequest http) {
        authService.requireAdmin();
        String word = body.get("word") == null ? null : body.get("word").toString();
        reviewService.addSensitiveWord(word, http.getRemoteAddr());
        return Result.ok();
    }

    @DeleteMapping("/sensitive-words/{id}")
    public Result<Void> deleteSensitiveWord(@PathVariable Long id, HttpServletRequest http) {
        authService.requireAdmin();
        reviewService.deleteSensitiveWord(id, http.getRemoteAddr());
        return Result.ok();
    }
}
