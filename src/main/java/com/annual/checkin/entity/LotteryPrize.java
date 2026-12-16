package com.annual.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lottery_prizes")
public class LotteryPrize {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long eventId;
    private String name;
    private Integer level;
    private Integer quota;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
