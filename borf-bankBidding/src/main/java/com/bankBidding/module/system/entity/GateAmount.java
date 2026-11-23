package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 晋级门槛（万元）：本赛季第 roundNo 轮，某类别支行在某指标上需达到的加投金额。 */
@Data
@TableName("biz_gate_amount")
public class GateAmount {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    /** 本轮轮次（达标后晋级到 roundNo + 1） */
    private Integer roundNo;
    /** 机构类别 A/B/C */
    private String orgClass;
    private String metricCode;
    /** 晋级所需金额（万元） */
    private BigDecimal amount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}