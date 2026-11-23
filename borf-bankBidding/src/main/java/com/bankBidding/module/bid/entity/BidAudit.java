package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("biz_bid_audit")
public class BidAudit {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Integer roundNo;
    private Long orgId;
    private String result;
    private String remark;
    private Long auditorId;
    private String auditorName;
    private LocalDateTime auditTime;

    public static final String PASS = "PASS";
    public static final String REJECT = "REJECT";
}