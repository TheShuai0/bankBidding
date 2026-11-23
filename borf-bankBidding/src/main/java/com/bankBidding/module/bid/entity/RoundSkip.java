package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 本轮不参与标记（一机构一轮一条）。 */
@Data
@TableName("biz_round_skip")
public class RoundSkip {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Integer roundNo;
    private Long orgId;
    private LocalDateTime skipTime;
    private String skipUserName;
}