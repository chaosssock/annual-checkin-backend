package com.annual.checkin.mapper;

import com.annual.checkin.entity.Employee;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface EmployeeMapper extends BaseMapper<Employee> {

    /** 双向匹配登录：工号 + 姓名（TRIM 后比较），统一返回一条或不返回。 */
    @Select("""
            SELECT * FROM employees
            WHERE event_id = #{eventId}
              AND emp_no = #{empNo}
              AND TRIM(name) = TRIM(#{name})
            LIMIT 1
            """)
    Employee selectForLogin(@Param("eventId") Long eventId,
                            @Param("empNo") String empNo,
                            @Param("name") String name);
}
