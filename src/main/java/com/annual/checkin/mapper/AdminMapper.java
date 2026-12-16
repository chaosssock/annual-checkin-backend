package com.annual.checkin.mapper;

import com.annual.checkin.entity.Admin;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface AdminMapper extends BaseMapper<Admin> {

    @Select("SELECT * FROM admins WHERE username = #{username} AND enabled = TRUE LIMIT 1")
    Admin selectByUsername(@Param("username") String username);
}
