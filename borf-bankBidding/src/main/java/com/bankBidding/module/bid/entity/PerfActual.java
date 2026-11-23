package com.bankBidding.module.bid.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 实绩（日均新增，万元）。同一统计区间只保留一个取数时点。 */
@Data
@TableName("biz_perf_actual")
public class PerfActual {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Long orgId;
    private String metricCode;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Long actualValue;
    private LocalDateTime fetchTime;
}