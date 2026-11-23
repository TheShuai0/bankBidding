package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 竞标申报：每轮每指标一行，addValue 为本轮新增竞标量。 */
@Data
@TableName("biz_bid")
public class Bid {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Integer roundNo;
    private Long orgId;
    private String metricCode;
    private Long allocSnapshot;
    private String classSnapshot;
    private Long gateSnapshot;
    private Long addValue;
    private Long cumValue;
    private Integer steps;
    private String status;
    private LocalDateTime submitTime;
    private Long submitUserId;
    private String submitUserName;
    private String requestId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;

    public static final String DRAFT = "DRAFT";
    public static final String SUBMITTED = "SUBMITTED";
    public static final String AUDIT_PASS = "AUDIT_PASS";
    public static final String AUDIT_REJECT = "AUDIT_REJECT";
}