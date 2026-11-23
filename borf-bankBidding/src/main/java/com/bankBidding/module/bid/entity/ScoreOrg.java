package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 机构总得分与全行排名。 */
@Data
@TableName("biz_score_org")
public class ScoreOrg {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Long orgId;
    private BigDecimal totalScore;
    private Integer rankNo;
    private LocalDateTime calcTime;
}