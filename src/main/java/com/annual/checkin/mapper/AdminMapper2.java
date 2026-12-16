package com.annual.checkin.mapper;

import com.annual.checkin.common.vo.EmployeeAdminVO;
import com.annual.checkin.common.vo.CheckinAdminVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 后台管理查询：员工名单、签到记录、未签到名单。
 * 用 <script> 支持动态条件；保持 H2/MySQL 双兼容。
 */
public interface AdminMapper2 {

    /** 员工名单（分页 count）。 */
    @Select("""
            <script>
            SELECT COUNT(*) FROM employees e
            <where>
              e.event_id = #{eventId}
              <if test="keyword != null and keyword != ''">
                AND (e.emp_no LIKE CONCAT('%',#{keyword},'%') OR e.name LIKE CONCAT('%',#{keyword},'%'))
              </if>
              <if test="deptId != null"> AND e.dept_id = #{deptId} </if>
              <if test="isGuest != null"> AND e.is_guest = #{isGuest} </if>
              <if test="checkedIn != null and checkedIn">
                AND EXISTS (SELECT 1 FROM checkins c WHERE c.employee_id = e.id AND c.event_id = e.event_id)
              </if>
              <if test="checkedIn != null and !checkedIn">
                AND NOT EXISTS (SELECT 1 FROM checkins c WHERE c.employee_id = e.id AND c.event_id = e.event_id)
              </if>
            </where>
            </script>
            """)
    long countEmployees(@Param("eventId") Long eventId, @Param("keyword") String keyword,
                        @Param("deptId") Long deptId, @Param("isGuest") Boolean isGuest,
                        @Param("checkedIn") Boolean checkedIn);

    /** 员工名单（分页 items）。 */
    @Select("""
            <script>
            SELECT e.id AS employee_id, e.emp_no, e.name, d.name AS dept_name,
                   e.phone_last4, e.is_guest, e.avatar_status,
                   CASE WHEN c.id IS NULL THEN FALSE ELSE TRUE END AS checked_in,
                   c.checked_at
            FROM employees e
            LEFT JOIN departments d ON e.dept_id = d.id
            LEFT JOIN checkins c ON c.employee_id = e.id AND c.event_id = e.event_id
            <where>
              e.event_id = #{eventId}
              <if test="keyword != null and keyword != ''">
                AND (e.emp_no LIKE CONCAT('%',#{keyword},'%') OR e.name LIKE CONCAT('%',#{keyword},'%'))
              </if>
              <if test="deptId != null"> AND e.dept_id = #{deptId} </if>
              <if test="isGuest != null"> AND e.is_guest = #{isGuest} </if>
              <if test="checkedIn != null and checkedIn">
                AND c.id IS NOT NULL
              </if>
              <if test="checkedIn != null and !checkedIn">
                AND c.id IS NULL
              </if>
            </where>
            ORDER BY e.id
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<EmployeeAdminVO> listEmployees(@Param("eventId") Long eventId, @Param("keyword") String keyword,
                                        @Param("deptId") Long deptId, @Param("isGuest") Boolean isGuest,
                                        @Param("checkedIn") Boolean checkedIn,
                                        @Param("offset") int offset, @Param("size") int size);

    /** 签到记录分页 count。 */
    @Select("""
            <script>
            SELECT COUNT(*) FROM checkins c
            JOIN employees e ON c.employee_id = e.id AND c.event_id = e.event_id
            <where>
              c.event_id = #{eventId}
              <if test="keyword != null and keyword != ''">
                AND (e.emp_no LIKE CONCAT('%',#{keyword},'%') OR e.name LIKE CONCAT('%',#{keyword},'%'))
              </if>
              <if test="deptId != null"> AND e.dept_id = #{deptId} </if>
              <if test="verifyMethod != null and verifyMethod != ''"> AND c.verify_method = #{verifyMethod} </if>
              <if test="source != null and source != ''"> AND c.source = #{source} </if>
            </where>
            </script>
            """)
    long countCheckins(@Param("eventId") Long eventId, @Param("keyword") String keyword,
                       @Param("deptId") Long deptId, @Param("verifyMethod") String verifyMethod,
                       @Param("source") String source);

    /** 签到记录分页 items。 */
    @Select("""
            <script>
            SELECT c.id AS checkin_id, e.emp_no, e.name, d.name AS dept_name,
                   c.checked_at, c.source, c.verify_method, c.geo_distance_m, c.remark,
                   adm.display_name AS operator_name
            FROM checkins c
            JOIN employees e ON c.employee_id = e.id AND c.event_id = e.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            LEFT JOIN admins adm ON c.operator_id = adm.id
            <where>
              c.event_id = #{eventId}
              <if test="keyword != null and keyword != ''">
                AND (e.emp_no LIKE CONCAT('%',#{keyword},'%') OR e.name LIKE CONCAT('%',#{keyword},'%'))
              </if>
              <if test="deptId != null"> AND e.dept_id = #{deptId} </if>
              <if test="verifyMethod != null and verifyMethod != ''"> AND c.verify_method = #{verifyMethod} </if>
              <if test="source != null and source != ''"> AND c.source = #{source} </if>
            </where>
            ORDER BY c.checked_at DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<CheckinAdminVO> listCheckins(@Param("eventId") Long eventId, @Param("keyword") String keyword,
                                      @Param("deptId") Long deptId, @Param("verifyMethod") String verifyMethod,
                                      @Param("source") String source,
                                      @Param("offset") int offset, @Param("size") int size);

    /** 导出签到明细（全量，不分页，含手机号密文用于解密）。 */
    @Select("""
            SELECT c.id AS checkin_id, e.emp_no, e.name, d.name AS dept_name,
                   e.phone_encrypted, e.phone_last4, e.is_guest,
                   c.checked_at, c.source, c.verify_method, c.geo_distance_m, c.remark,
                   adm.display_name AS operator_name
            FROM checkins c
            JOIN employees e ON c.employee_id = e.id AND c.event_id = e.event_id
            LEFT JOIN departments d ON e.dept_id = d.id
            LEFT JOIN admins adm ON c.operator_id = adm.id
            WHERE c.event_id = #{eventId}
            ORDER BY c.checked_at
            """)
    List<CheckinAdminVO> exportCheckins(@Param("eventId") Long eventId);

    /** 导出未签到名单（全量）。 */
    @Select("""
            SELECT e.id AS employee_id, e.emp_no, e.name, d.name AS dept_name,
                   e.phone_encrypted, e.phone_last4, e.is_guest, e.avatar_status
            FROM employees e
            LEFT JOIN departments d ON e.dept_id = d.id
            WHERE e.event_id = #{eventId}
              AND NOT EXISTS (SELECT 1 FROM checkins c WHERE c.employee_id = e.id AND c.event_id = e.event_id)
            ORDER BY d.sort_order, e.id
            """)
    List<EmployeeAdminVO> exportAbsent(@Param("eventId") Long eventId);
}
