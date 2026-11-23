package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sys_season")
public class Season {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String code;
    private String name;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
    /** NULL / CALCULATED / PUBLISHED */
    private String scoreStatus;
    private LocalDateTime scoreCalcTime;
    private LocalDateTime scorePublishTime;
    private LocalDateTime scoreWithdrawTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}