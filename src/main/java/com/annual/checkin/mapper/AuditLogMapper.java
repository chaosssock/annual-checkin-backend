package com.annual.checkin.mapper;

import com.annual.checkin.entity.AuditLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface AuditLogMapper extends BaseMapper<AuditLog> {

    /** 审计日志查询（带管理员姓名），倒序。分页在 Service 层做（数据量小）。 */
    @Select("""
            <script>
            SELECT a.id, a.admin_id AS admin_id, a.action, a.target, a.detail_json AS detail_json,
                   a.ip, a.created_at AS created_at, adm.display_name AS admin_name
            FROM audit_logs a
            LEFT JOIN admins adm ON a.admin_id = adm.id
            <where>
              <if test="action != null and action != ''"> AND a.action = #{action} </if>
              <if test="adminId != null"> AND a.admin_id = #{adminId} </if>
            </where>
            ORDER BY a.id DESC
            </script>
            """)
    List<AuditLog> selectWithAdmin(@Param("action") String action, @Param("adminId") Long adminId);
}
