package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_org")
public class Org {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String orgCode;
    private String name;
    private String shortName;
    private String orgLevel;
    /** A/B/C，由后台维护，决定晋级门槛 */
    private String orgClass;
    private LocalDateTime classUpdateTime;
    private Long wecomDeptId;
    private Integer sort;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}