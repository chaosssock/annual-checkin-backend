package com.annual.checkin.service;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.vo.WinnerVO;
import com.annual.checkin.entity.Event;
import com.annual.checkin.entity.LotteryPrize;
import com.annual.checkin.entity.LotteryWinner;
import com.annual.checkin.event.ScreenEvent;
import com.annual.checkin.mapper.EventMapper;
import com.annual.checkin.mapper.LotteryMapper;
import com.annual.checkin.mapper.LotteryPrizeMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** 抽奖：奖项 CRUD + 开奖 + 作废。正确性靠 lottery_winners 唯一索引，不靠 Redis 锁。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LotteryService {

    private static final Object DRAW_LOCK = new Object();

    private final LotteryMapper lotteryMapper;
    private final LotteryPrizeMapper prizeMapper;
    private final EventMapper eventMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    /** 奖项列表（带已抽数量）。 */
    public List<PrizeVO> prizes(Long eventId) {
        return prizeMapper.selectList(Wrappers.<LotteryPrize>lambdaQuery()
                        .eq(LotteryPrize::getEventId, eventId)
                        .orderByAsc(LotteryPrize::getSortOrder, LotteryPrize::getId))
                .stream().map(p -> new PrizeVO(p.getId(), p.getName(), p.getLevel(), p.getQuota(),
                        lotteryMapper.countDrawn(eventId, p.getId()), p.getSortOrder())).toList();
    }

    @Data
    public static class PrizeVO {
        final Long prizeId;
        final String name;
        final Integer level;
        final Integer quota;
        final Integer drawn;
        final Integer sortOrder;
        public PrizeVO(Long prizeId, String name, Integer level, Integer quota, Integer drawn, Integer sortOrder) {
            this.prizeId = prizeId; this.name = name; this.level = level;
            this.quota = quota; this.drawn = drawn; this.sortOrder = sortOrder;
        }
    }

    public Long addPrize(Long eventId, String name, Integer level, Integer quota, Integer sortOrder) {
        if (name == null || name.isBlank() || level == null || quota == null || quota < 1) {
            throw new BizException(ErrorCode.PARAM_ERROR, "name/level/quota 必填且 quota≥1");
        }
        LotteryPrize p = new LotteryPrize();
        p.setEventId(eventId);
        p.setName(name.trim());
        p.setLevel(level);
        p.setQuota(quota);
        p.setSortOrder(sortOrder == null ? 0 : sortOrder);
        prizeMapper.insert(p);
        auditService.record("PRIZE_ADD", p.getName(), Map.of("quota", quota));
        return p.getId();
    }

    public void updatePrize(Long eventId, Long prizeId, String name, Integer quota, Integer sortOrder) {
        LotteryPrize p = requirePrize(eventId, prizeId);
        LotteryPrize update = new LotteryPrize();
        update.setId(prizeId);
        if (name != null && !name.isBlank()) update.setName(name.trim());
        if (quota != null && quota >= 1) update.setQuota(quota);
        if (sortOrder != null) update.setSortOrder(sortOrder);
        prizeMapper.updateById(update);
        auditService.record("PRIZE_UPDATE", p.getName(), Map.of("quota", quota));
    }

    public void deletePrize(Long eventId, Long prizeId) {
        LotteryPrize p = requirePrize(eventId, prizeId);
        if (lotteryMapper.countDrawn(eventId, prizeId) > 0) {
            throw new BizException(ErrorCode.PRIZE_HAS_WINNERS);
        }
        prizeMapper.deleteById(prizeId);
        auditService.record("PRIZE_DELETE", p.getName(), null);
    }

    private LotteryPrize requirePrize(Long eventId, Long prizeId) {
        LotteryPrize p = prizeMapper.selectById(prizeId);
        if (p == null || !eventId.equals(p.getEventId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "奖项不存在");
        }
        return p;
    }

    /** 开奖结果。 */
    @Data
    public static class DrawResult {
        private List<WinnerVO> winners = new ArrayList<>();
        private int remainingQuota;
        private int candidatePoolSize;
    }

    /**
     * 开奖。进程内同步锁防并发重入；多实例部署时改 Redis 锁。
     * 正确性仍由唯一索引保证：冲突候选人跳过。
     */
    @Transactional(rollbackFor = Exception.class)
    public DrawResult draw(Long eventId, Long prizeId, String ip) {
        synchronized (DRAW_LOCK) {
            LotteryPrize prize = requirePrize(eventId, prizeId);
            int drawn = lotteryMapper.countDrawn(eventId, prizeId);
            int remaining = prize.getQuota() - drawn;
            if (remaining <= 0) throw new BizException(ErrorCode.LOTTERY_NO_QUOTA, "该奖项名额已用完");

            Event event = eventMapper.selectById(eventId);
            boolean guestCan = event != null && Boolean.TRUE.equals(event.getGuestCanLottery());
            List<WinnerVO> candidates = new ArrayList<>(lotteryMapper.candidates(eventId, guestCan));
            if (candidates.isEmpty()) throw new BizException(ErrorCode.LOTTERY_NO_QUOTA, "候选池为空");

            Collections.shuffle(candidates);
            int n = Math.min(remaining, candidates.size());
            DrawResult result = new DrawResult();
            result.setCandidatePoolSize(candidates.size());
            Long operator = currentAdminId();
            LocalDateTime now = LocalDateTime.now();

            for (WinnerVO c : candidates) {
                if (result.getWinners().size() >= n) break;
                LotteryWinner w = new LotteryWinner();
                w.setEventId(eventId);
                w.setPrizeId(prizeId);
                w.setEmployeeId(c.getEmployeeId());
                w.setDrawnAt(now);
                w.setDrawnBy(operator);
                w.setStatus("confirmed");
                int inserted = lotteryMapper.insertWinnerIdempotent(w);
                if (inserted == 0) continue; // 唯一索引冲突：已被中过，跳过
                WinnerVO win = new WinnerVO();
                win.setEmployeeId(c.getEmployeeId());
                win.setName(c.getName());
                win.setDeptName(c.getDeptName());
                win.setAvatarUrl(c.getAvatarUrl());
                win.setPrizeName(prize.getName());
                win.setDrawnAt(now);
                result.getWinners().add(win);
            }

            result.setRemainingQuota(prize.getQuota() - lotteryMapper.countDrawn(eventId, prizeId));
            eventPublisher.publishEvent(new ScreenEvent(this, "lottery", Map.of(
                    "prizeId", prizeId, "prizeName", prize.getName(),
                    "winners", result.getWinners(), "remainingQuota", result.getRemainingQuota())));
            auditService.record("LOTTERY_DRAW", prize.getName(),
                    Map.of("count", result.getWinners().size(), "prizeId", prizeId), ip);
            return result;
        }
    }

    public List<WinnerVO> winners(Long eventId, Long prizeId) {
        return lotteryMapper.allWinners(eventId, prizeId);
    }

    /** 作废中奖记录；名额不自动回补，需重新开奖。 */
    @Transactional(rollbackFor = Exception.class)
    public void voidWinner(Long eventId, Long winnerId, String reason, String ip) {
        if (reason == null || reason.isBlank()) throw new BizException(ErrorCode.PARAM_ERROR, "作废原因必填");
        // 直接通过 Mapper 更新（LotteryWinner 未建 BaseMapper，用 SQL）
        int rows = lotteryMapper.voidWinner(eventId, winnerId, reason);
        if (rows == 0) throw new BizException(ErrorCode.PARAM_ERROR, "中奖记录不存在或已作废");
        auditService.record("LOTTERY_VOID", "winner:" + winnerId, Map.of("reason", reason), ip);
    }

    private Long currentAdminId() {
        Object id = StpUtil.getLoginIdDefaultNull();
        return id == null ? null : Long.parseLong(id.toString());
    }
}
