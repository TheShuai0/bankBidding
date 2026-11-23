package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    /** Web 登录账号 */
    private String username;
    /** PBKDF2 口令哈希，永不出现在接口响应里 */
    @JsonIgnore
    private String passwordHash;
    /** 企业微信 userid（可选，保留兼容） */
    private String wecomUserid;
    private String name;
    private String avatar;
    private Long orgId;
    private String role;
    private String jobTitle;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}