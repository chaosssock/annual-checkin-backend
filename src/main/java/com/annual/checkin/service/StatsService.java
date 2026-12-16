package com.annual.checkin.service;

import com.annual.checkin.common.vo.*;
import com.annual.checkin.mapper.StatsMapper;
import com.annual.checkin.util.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 统计聚合服务：总览、部门实到率、入场曲线。大屏与后台共用。 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final StatsMapper statsMapper;

    /** 总览统计。 */
    public OverviewVO overview(Long eventId) {
        OverviewRaw raw = statsMapper.countOverview(eventId);
        if (raw == null) raw = new OverviewRaw();

        OverviewVO vo = new OverviewVO();
        vo.setExpected(raw.getExpected());
        vo.setArrived(raw.getArrived());
        vo.setGuestArrived(raw.getGuestArrived());
        vo.setRate(rate(raw.getArrived(), raw.getExpected()));

        VerifyMethodVO vm = new VerifyMethodVO();
        for (VerifyRaw r : statsMapper.countByVerifyMethod(eventId)) {
            String m = r.getVerifyMethod();
            if ("geo".equals(m)) vm.setGeo(r.getCnt());
            else if ("code".equals(m)) vm.setCode(r.getCnt());
            else if ("manual".equals(m)) vm.setManual(r.getCnt());
        }
        vo.setByVerifyMethod(vm);
        vo.setPendingAvatars(statsMapper.countPendingAvatars(eventId));
        vo.setPendingWishes(statsMapper.countPendingWishes(eventId));
        return vo;
    }

    /** 部门实到率，按 sortOrder 排序；rate 在此计算（SQL 不担责）。 */
    public List<DeptStatVO> departments(Long eventId) {
        List<DeptStatVO> list = statsMapper.deptStats(eventId);
        for (DeptStatVO d : list) {
            d.setRate(rate(d.getArrived(), d.getExpected()));
        }
        return list;
    }

    /** 入场曲线：按 bucketMinutes 对齐到分钟边界分桶。 */
    public List<TimelinePointVO> timeline(Long eventId, int bucketMinutes) {
        int bucket = bucketMinutes <= 0 ? 5 : bucketMinutes;
        List<LocalDateTime> times = statsMapper.allCheckinTimes(eventId);

        // key = 对齐到桶起点的时间，value = 计数；LinkedHashMap 保证按时间升序输出
        Map<LocalDateTime, Long> buckets = new LinkedHashMap<>();
        for (LocalDateTime t : times) {
            LocalDateTime key = alignToBucket(t, bucket);
            buckets.merge(key, 1L, Long::sum);
        }

        List<TimelinePointVO> result = new ArrayList<>(buckets.size());
        buckets.forEach((k, v) -> result.add(new TimelinePointVO(TimeUtil.iso(k), v)));
        return result;
    }

    /** 把时间点向下对齐到 bucket 的整数倍边界（基于当天的 00:00）。 */
    private LocalDateTime alignToBucket(LocalDateTime t, int bucket) {
        LocalDateTime midnight = t.truncatedTo(ChronoUnit.DAYS);
        long minutes = ChronoUnit.MINUTES.between(midnight, t);
        long aligned = (minutes / bucket) * bucket;
        return midnight.plusMinutes(aligned);
    }

    /** 实到率，保留 4 位小数；分母为 0 时返回 0。 */
    private double rate(long arrived, long expected) {
        if (expected <= 0) return 0.0;
        return Math.round((arrived * 10000.0 / expected)) / 10000.0;
    }
}
