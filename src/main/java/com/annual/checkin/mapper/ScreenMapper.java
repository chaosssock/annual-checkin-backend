package com.annual.checkin.mapper;

import com.annual.checkin.common.vo.CurrentPrizeVO;
import com.annual.checkin.common.vo.RecentCheckinVO;
import com.annual.checkin.common.vo.WallSlotVO;
import com.annual.checkin.common.vo.WishVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 大屏展示数据查询。SQL 保持 H2(MySQL 兼容模式) 与 MySQL 8 双兼容。
 * 头像 URL 只下发审核通过的（avatar_status='approved'），防止未审图片上墙。
 */
public interface ScreenMapper {

    /** 最近 N 条签到（含部门与已审头像）。 */
    @Select("""
            SELECT c.employee_id AS employee_id, e.name AS name, d.name AS dept_name,
                   CASE WHEN e.avatar_status = 'approved' THEN e.avatar_url ELSE NULL END AS avatar_url,
                   c.checked_at AS checked_at
            FROM checkins c
            JOIN employees e ON c.employee_id = e.id AND c.event_id = e.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE c.event_id = #{eventId}
            ORDER BY c.checked_at DESC
            LIMIT #{limit}
            """)
    List<RecentCheckinVO> recentCheckins(@Param("eventId") Long eventId, @Param("limit") int limit);

    /**
     * 头像墙格子：全部非嘉宾应到员工。
     * 已签到的排前面（按签到时间升序），未签到的排后面（按 id 升序），
     * 使前端按顺序点亮格子时呈现「先到先亮」效果。
     */
    @Select("""
            SELECT e.id AS employee_id, e.name AS name, d.name AS dept_name,
                   CASE WHEN e.avatar_status = 'approved' THEN e.avatar_url ELSE NULL END AS avatar_url,
                   c.checked_at AS checked_at
            FROM employees e
            LEFT JOIN departments d ON e.dept_id = d.id
            LEFT JOIN checkins c ON c.employee_id = e.id AND c.event_id = e.event_id
            WHERE e.event_id = #{eventId} AND e.is_guest = FALSE
            ORDER BY (CASE WHEN c.checked_at IS NULL THEN 1 ELSE 0 END), c.checked_at, e.id
            """)
    List<WallSlotVO> wallSlots(@Param("eventId") Long eventId);

    /** 已审核通过的祝福语（按时间倒序，最多 50 条）。 */
    @Select("""
            SELECT w.id AS id, e.name AS name, d.name AS dept_name,
                   w.content AS content, w.created_at AS created_at
            FROM wishes w
            JOIN employees e ON w.employee_id = e.id AND w.event_id = e.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE w.event_id = #{eventId} AND w.status = 'approved'
            ORDER BY w.created_at DESC
            LIMIT 50
            """)
    List<WishVO> approvedWishes(@Param("eventId") Long eventId);

    /** 当前抽奖奖项：有奖池且已开过奖的第一个奖项（按 sort_order）。 */
    @Select("""
            SELECT p.id AS prize_id, p.name AS name, p.quota AS quota,
                   (SELECT COUNT(*) FROM lottery_winners w
                     WHERE w.prize_id = p.id AND w.event_id = p.event_id AND w.status = 'confirmed') AS drawn
            FROM lottery_prizes p
            WHERE p.event_id = #{eventId}
              AND EXISTS (SELECT 1 FROM lottery_winners w2
                          WHERE w2.prize_id = p.id AND w2.event_id = p.event_id AND w2.status = 'confirmed')
            ORDER BY p.sort_order, p.id
            LIMIT 1
            """)
    CurrentPrizeVO currentPrize(@Param("eventId") Long eventId);
}
