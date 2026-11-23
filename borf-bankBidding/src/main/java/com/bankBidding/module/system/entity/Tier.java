package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("biz_tier")
public class Tier {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private String code;
    private String name;
    /** Q 值阈值（含），Q = 累计竞标量 ÷ 本类首轮门槛 */
    private BigDecimal minQ;
    private BigDecimal maxQ;
    private BigDecimal baseScore;
    private BigDecimal coefHit;
    private BigDecimal coefBase;
    private BigDecimal coefBelow;
    private String tagClass;
    private Integer sort;
}