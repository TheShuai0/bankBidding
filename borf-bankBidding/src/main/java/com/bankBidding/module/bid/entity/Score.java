package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 计分明细（逐指标）。 */
@Data
@TableName("biz_score")
public class Score {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Long orgId;
    private String metricCode;
    private String classCode;
    private Long allocValue;
    private Long cumValue;
    private Long targetValue;
    private Long actualValue;
    private Long gateValue;
    private BigDecimal qValue;
    private String tierCode;
    private BigDecimal baseScore;
    private BigDecimal coef;
    private BigDecimal score;
    private LocalDateTime calcTime;
}