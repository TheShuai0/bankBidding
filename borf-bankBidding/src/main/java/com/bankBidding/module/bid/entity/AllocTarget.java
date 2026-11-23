package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 总行下达的分配目标（逐机构逐指标）。 */
@Data
@TableName("biz_alloc_target")
public class AllocTarget {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    /** 所属轮次（第 N 轮），同一赛季每轮可各配一套目标 */
    private Integer roundNo;
    private Long orgId;
    private String metricCode;
    private Long allocValue;
    /** 本机构累计加投上限系数，null 表示取轮次全局值 */
    private BigDecimal capCoef;
    /** NOT_ISSUED / ISSUED / WITHDRAWN */
    private String status;
    private LocalDateTime issueTime;
    private String issuer;
    private String withdrawReason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}