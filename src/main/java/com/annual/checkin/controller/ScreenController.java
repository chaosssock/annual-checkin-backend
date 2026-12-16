package com.annual.checkin.controller;

import com.annual.checkin.common.Result;
import com.annual.checkin.common.vo.PollResultVO;
import com.annual.checkin.common.vo.ScreenStateVO;
import com.annual.checkin.service.ScreenService;
import com.annual.checkin.service.ScreenSseHub;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 大屏接口（无需登录）。首屏 state → SSE 实时增量；SSE 不可用时降级 poll。 */
@RestController
@RequestMapping("/api/screen")
@RequiredArgsConstructor
public class ScreenController {

    private final ScreenService screenService;
    private final ScreenSseHub hub;

    /** 全量状态快照：大屏首屏加载用。 */
    @GetMapping("/state")
    public Result<ScreenStateVO> state() {
        return Result.ok(screenService.snapshot());
    }

    /** SSE 事件流：断线自动重连，浏览器原生 EventSource 行为。 */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return hub.subscribe();
    }

    /**
     * 轮询降级：传入上次的 version。
     * 仅当服务端版本与传入版本不同时返回全量快照，否则 changed=false（省带宽）。
     */
    @GetMapping("/poll")
    public Result<PollResultVO> poll(@RequestParam(name = "version", defaultValue = "0") long version) {
        if (version == hub.currentVersion()) {
            return Result.ok(PollResultVO.unchanged());
        }
        return Result.ok(PollResultVO.changed(screenService.snapshot()));
    }
}
