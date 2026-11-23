package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("biz_metric")
public class Metric {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    /** 项目编码（建赛季时的内置项目为 DEP / LOAN / WLTH，新增项目自动生成 M4、M5…） */
    private String code;
    private String name;
    private String unit;
    private BigDecimal weight;
    private String color;
    private Integer sort;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}