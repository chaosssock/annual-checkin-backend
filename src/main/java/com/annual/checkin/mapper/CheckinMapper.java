package com.annual.checkin.mapper;

import com.annual.checkin.entity.Checkin;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;

public interface CheckinMapper extends BaseMapper<Checkin> {

    /**
     * 幂等写入：唯一索引 uk_event_employee 保证一人一次。
     * 返回 1 = 新增，0 = 已存在（MySQL/H2 在 ON DUPLICATE KEY UPDATE id=id 时，
     * 重复行 affectedRows 为 0）。
     *
     * ⚠️ 这是签到幂等的唯一来源，禁止用 Redis 锁替代。
     */
    @Insert("""
            INSERT INTO checkins (event_id, employee_id, checked_at, source, verify_method,
                                  geo_distance_m, geo_accuracy_m, operator_id, remark, ip, user_agent)
            VALUES (#{e.eventId}, #{e.employeeId}, #{e.checkedAt}, #{e.source}, #{e.verifyMethod},
                    #{e.geoDistanceM}, #{e.geoAccuracyM}, #{e.operatorId}, #{e.remark}, #{e.ip}, #{e.userAgent})
            ON DUPLICATE KEY UPDATE id = id
            """)
    int insertIdempotent(@Param("e") Checkin checkin);

    @Select("""
            SELECT * FROM checkins
            WHERE event_id = #{eventId} AND employee_id = #{employeeId}
            LIMIT 1
            """)
    Checkin selectByEmployee(@Param("eventId") Long eventId, @Param("employeeId") Long employeeId);
}
