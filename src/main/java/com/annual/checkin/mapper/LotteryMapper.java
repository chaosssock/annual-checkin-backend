package com.annual.checkin.mapper;

import com.annual.checkin.common.vo.WinnerVO;
import com.annual.checkin.entity.LotteryWinner;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;

import java.util.List;

/** 抽奖数据查询与写入（大屏展示中奖名单 + 开奖）。 */
public interface LotteryMapper {

    @Select("""
            SELECT e.id AS employee_id, e.name AS name, d.name AS dept_name,
                   CASE WHEN e.avatar_status = 'approved' THEN e.avatar_url ELSE NULL END AS avatar_url,
                   p.name AS prize_name, w.drawn_at AS drawn_at
            FROM lottery_winners w
            JOIN employees e ON w.employee_id = e.id AND w.event_id = e.event_id
            JOIN lottery_prizes p ON w.prize_id = p.id AND p.event_id = w.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE w.event_id = #{eventId} AND w.status = 'confirmed'
            ORDER BY p.level, w.drawn_at
            """)
    List<WinnerVO> confirmedWinners(@Param("eventId") Long eventId);

    /** 中奖名单（含作废，供后台查询）。 */
    @Select("""
            <script>
            SELECT w.id AS id, w.employee_id, e.emp_no, e.name, d.name AS dept_name,
                   p.name AS prize_name, w.drawn_at, w.status
            FROM lottery_winners w
            JOIN employees e ON w.employee_id = e.id AND w.event_id = e.event_id
            JOIN lottery_prizes p ON w.prize_id = p.id AND p.event_id = w.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE w.event_id = #{eventId}
            <if test="prizeId != null"> AND w.prize_id = #{prizeId} </if>
            ORDER BY w.drawn_at DESC
            </script>
            """)
    List<WinnerVO> allWinners(@Param("eventId") Long eventId, @Param("prizeId") Long prizeId);

    /**
     * 开奖候选池：已签到 且 未中过任意奖（uk_lottery_event_emp 保证每人只中一次）。
     * guest_can_lottery=false 时排除外部嘉宾。
     */
    @Select("""
            <script>
            SELECT e.id AS employee_id, e.name AS name, d.name AS dept_name,
                   CASE WHEN e.avatar_status = 'approved' THEN e.avatar_url ELSE NULL END AS avatar_url
            FROM employees e
            JOIN checkins c ON c.employee_id = e.id AND c.event_id = e.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE e.event_id = #{eventId}
              AND NOT EXISTS (SELECT 1 FROM lottery_winners w
                              WHERE w.employee_id = e.id AND w.event_id = e.event_id AND w.status = 'confirmed')
            <if test="!guestCanLottery"> AND e.is_guest = FALSE </if>
            ORDER BY e.id
            </script>
            """)
    List<WinnerVO> candidates(@Param("eventId") Long eventId, @Param("guestCanLottery") boolean guestCanLottery);

    /** 写入中奖记录；唯一索引保证每人限中一次，重复写入受影响行数为 0。 */
    @Insert("""
            INSERT INTO lottery_winners (event_id, prize_id, employee_id, drawn_at, drawn_by, status)
            VALUES (#{w.eventId}, #{w.prizeId}, #{w.employeeId}, #{w.drawnAt}, #{w.drawnBy}, 'confirmed')
            ON DUPLICATE KEY UPDATE id = id
            """)
    int insertWinnerIdempotent(@Param("w") LotteryWinner winner);

    /** 某奖项已中奖（有效）人数。 */
    @Select("""
            SELECT COUNT(*) FROM lottery_winners
            WHERE event_id = #{eventId} AND prize_id = #{prizeId} AND status = 'confirmed'
            """)
    int countDrawn(@Param("eventId") Long eventId, @Param("prizeId") Long prizeId);

    /** 作废中奖记录（仅 confirmed → void 才更新成功）。 */
    @Update("""
            UPDATE lottery_winners SET status = 'void', void_reason = #{reason}
            WHERE id = #{id} AND event_id = #{eventId} AND status = 'confirmed'
            """)
    int voidWinner(@Param("eventId") Long eventId, @Param("id") Long id, @Param("reason") String reason);

    /** 清空中奖记录（测试用）。 */
    @Delete("DELETE FROM lottery_winners")
    int deleteWinnersAll();
}
