package com.annual.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lottery_winners")
public class LotteryWinner {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long eventId;
    private Long prizeId;
    private Long employeeId;
    private LocalDateTime drawnAt;
    private Long drawnBy;
    private String status;
    private String voidReason;
}
