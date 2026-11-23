package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 激励费用：赛季第 roundNo 轮、某指标的奖励费（元）。 */
@Data
@TableName("biz_incentive_fee")
public class IncentiveFee {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Integer roundNo;
    private String metricCode;
    /** 奖励费（元） */
    private BigDecimal amount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}