package com.annual.checkin.mapper;

import com.annual.checkin.common.vo.DeptStatVO;
import com.annual.checkin.common.vo.OverviewRaw;
import com.annual.checkin.common.vo.VerifyRaw;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 统计聚合查询。SQL 保持 H2(MySQL 兼容模式) 与 MySQL 8 双兼容：
 * 不用 DATE_FORMAT 等方言函数，时间分桶放到 Java 侧做。
 */
public interface StatsMapper {

    /** 应到 / 实到 / 嘉宾实到。嘉宾不计入 expected 与 arrived。 */
    @Select("""
            SELECT
              SUM(CASE WHEN e.is_guest = FALSE THEN 1 ELSE 0 END) AS expected,
              SUM(CASE WHEN e.is_guest = FALSE AND c.id IS NOT NULL THEN 1 ELSE 0 END) AS arrived,
              SUM(CASE WHEN e.is_guest = TRUE  AND c.id IS NOT NULL THEN 1 ELSE 0 END) AS guest_arrived
            FROM employees e
            LEFT JOIN checkins c ON c.employee_id = e.id AND c.event_id = e.event_id
            WHERE e.event_id = #{eventId}
            """)
    OverviewRaw countOverview(@Param("eventId") Long eventId);

    /** 校验方式分布（定位 / 动态码 / 人工补签），与实到口径一致，排除外部嘉宾。 */
    @Select("""
            SELECT c.verify_method AS verify_method, COUNT(*) AS cnt
            FROM checkins c
            JOIN employees e ON c.employee_id = e.id AND c.event_id = e.event_id
            WHERE c.event_id = #{eventId} AND e.is_guest = FALSE
            GROUP BY c.verify_method
            """)
    List<VerifyRaw> countByVerifyMethod(@Param("eventId") Long eventId);

    @Select("SELECT COUNT(*) FROM employees WHERE event_id = #{eventId} AND avatar_status = 'pending'")
    long countPendingAvatars(@Param("eventId") Long eventId);

    @Select("SELECT COUNT(*) FROM wishes WHERE event_id = #{eventId} AND status = 'pending'")
    long countPendingWishes(@Param("eventId") Long eventId);

    /**
     * 部门实到率。expected/arrived 均排除外部嘉宾。
     * 相关子查询在 H2 与 MySQL 均支持。
     */
    @Select("""
            SELECT d.id AS dept_id, d.name AS name, d.sort_order AS sort_order,
              (SELECT COUNT(*) FROM employees e
                 WHERE e.event_id = d.event_id AND e.dept_id = d.id AND e.is_guest = FALSE) AS expected,
              (SELECT COUNT(*) FROM employees e
                 JOIN checkins c ON c.employee_id = e.id AND c.event_id = e.event_id
                 WHERE e.event_id = d.event_id AND e.dept_id = d.id AND e.is_guest = FALSE) AS arrived
            FROM departments d
            WHERE d.event_id = #{eventId}
            ORDER BY d.sort_order, d.id
            """)
    List<DeptStatVO> deptStats(@Param("eventId") Long eventId);

    /** 全部签到时间（用于 Java 侧分桶，规避 SQL 方言差异）。 */
    @Select("SELECT checked_at FROM checkins WHERE event_id = #{eventId} ORDER BY checked_at")
    List<LocalDateTime> allCheckinTimes(@Param("eventId") Long eventId);
}
