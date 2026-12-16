package com.annual.checkin.mapper;

import com.annual.checkin.common.vo.WishVO;
import com.annual.checkin.entity.Wish;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface WishMapper extends BaseMapper<Wish> {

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
