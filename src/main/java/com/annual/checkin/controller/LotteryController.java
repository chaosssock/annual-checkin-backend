package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.common.vo.WinnerVO;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.LotteryService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 后台抽奖（仅 admin）：奖项 CRUD、开奖、中奖名单、作废。 */
@RestController
@RequestMapping("/api/admin/lottery")
@RequiredArgsConstructor
public class LotteryController {

    private final LotteryService lotteryService;
    private final AuthService authService;

    @GetMapping("/prizes")
    public Result<List<LotteryService.PrizeVO>> prizes() {
        authService.requireAdmin();
        return Result.ok(lotteryService.prizes(authService.currentEventId()));
    }

    @PostMapping("/prizes")
    public Result<Map<String, Object>> addPrize(@RequestBody Map<String, Object> body) {
        authService.requireAdmin();
        Long id = lotteryService.addPrize(authService.currentEventId(),
                str(body.get("name")), intVal(body.get("level")),
                intVal(body.get("quota")), intVal(body.get("sortOrder")));
        return Result.ok(Map.of("prizeId", id));
    }

    @PutMapping("/prizes/{prizeId}")
    public Result<Void> updatePrize(@PathVariable Long prizeId, @RequestBody Map<String, Object> body) {
        authService.requireAdmin();
        lotteryService.updatePrize(authService.currentEventId(), prizeId,
                str(body.get("name")), intVal(body.get("quota")), intVal(body.get("sortOrder")));
        return Result.ok();
    }

    @DeleteMapping("/prizes/{prizeId}")
    public Result<Void> deletePrize(@PathVariable Long prizeId) {
        authService.requireAdmin();
        lotteryService.deletePrize(authService.currentEventId(), prizeId);
        return Result.ok();
    }

    @PostMapping("/draw")
    public Result<LotteryService.DrawResult> draw(@RequestBody Map<String, Object> body,
                                                   HttpServletRequest http) {
        authService.requireAdmin();
        Integer prizeId = intVal(body.get("prizeId"));
        if (prizeId == null) {
            throw new com.annual.checkin.common.BizException(
                    com.annual.checkin.common.ErrorCode.PARAM_ERROR, "prizeId 必填");
        }
        return Result.ok(lotteryService.draw(authService.currentEventId(), prizeId.longValue(), http.getRemoteAddr()));
    }

    @GetMapping("/winners")
    public Result<List<WinnerVO>> winners(@RequestParam(required = false) Long prizeId) {
        authService.requireAdmin();
        return Result.ok(lotteryService.winners(authService.currentEventId(), prizeId));
    }

    @PostMapping("/winners/{id}/void")
    public Result<Void> voidWinner(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                   HttpServletRequest http) {
        authService.requireAdmin();
        lotteryService.voidWinner(authService.currentEventId(), id, str(body.get("reason")), http.getRemoteAddr());
        return Result.ok();
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }
    private static Integer intVal(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.valueOf(o.toString()); } catch (NumberFormatException e) { return null; }
    }
}
