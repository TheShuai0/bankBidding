package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 敏感操作留痕：类别调整、目标撤回、公示撤销、计分发布等。 */
@Data
@TableName("sys_op_log")
public class OpLog {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private String action;
    private String target;
    private String detail;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime opTime;
}