package com.annual.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("employees")
public class Employee {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long eventId;
    private String empNo;
    private String name;
    private Long deptId;
    @TableField(exist = false)
    private String deptName;
    private byte[] phoneEncrypted;
    private String phoneLast4;
    private String email;
    private Boolean isGuest;
    private String avatarUrl;
    private String avatarStatus;
    private String avatarRejectReason;
    private LocalDateTime avatarUploadedAt;
    private Long avatarReviewedBy;
    private LocalDateTime avatarReviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
