package com.annual.checkin.mapper;

import com.annual.checkin.common.vo.WishVO;
import com.annual.checkin.entity.Wish;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;

import java.util.List;

public interface WishMapper extends BaseMapper<Wish> {

    /** 查询我的祝福语（每人一条，uk_event_employee）。 */
    @Select("""
            SELECT * FROM wishes
            WHERE event_id = #{eventId} AND employee_id = #{employeeId}
            LIMIT 1
            """)
    Wish selectMine(@Param("eventId") Long eventId, @Param("employeeId") Long employeeId);

    /**
     * 覆盖式 upsert：靠 uk_event_employee 幂等。
     * 重新提交会重置为待审并清空驳回原因/审核人。
     */
    @Insert("""
            INSERT INTO wishes (event_id, employee_id, content, status, reject_reason,
                                reviewed_by, reviewed_at, created_at, updated_at)
            VALUES (#{w.eventId}, #{w.employeeId}, #{w.content}, #{w.status}, NULL,
                    NULL, NULL, #{w.createdAt}, #{w.updatedAt})
            ON DUPLICATE KEY UPDATE
                content = #{w.content},
                status = #{w.status},
                reject_reason = NULL,
                reviewed_by = NULL,
                reviewed_at = NULL,
                updated_at = #{w.updatedAt}
            """)
    int upsertMine(@Param("w") Wish wish);

    /** 祝福语审核列表（含员工/部门），倒序。分页在 Service 做。 */
    @Select("""
            <script>
            SELECT w.id, w.employee_id, w.content, w.status, w.reject_reason,
                   w.created_at, w.reviewed_at, e.name, d.name AS dept_name
            FROM wishes w
            JOIN employees e ON w.employee_id = e.id AND w.event_id = e.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE w.event_id = #{eventId}
            <if test="status != null and status != ''"> AND w.status = #{status} </if>
            ORDER BY w.id DESC
            </script>
            """)
    List<WishVO> listForReview(@Param("eventId") Long eventId, @Param("status") String status);
}
