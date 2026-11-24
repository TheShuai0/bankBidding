-- ============================================================
-- 表：sys_user（用户）
-- 用途：登录账号：总行管理员与支行竞标人，1:1 绑定机构
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `sys_user` (
  `id` bigint NOT NULL,
  `username` varchar(64) DEFAULT NULL COMMENT '登录账号',
  `password_hash` varchar(200) DEFAULT NULL COMMENT 'PBKDF2 口令哈希',
  `wecom_userid` varchar(64) DEFAULT NULL COMMENT '企业微信 userid（可选）',
  `name` varchar(64) NOT NULL,
  `avatar` varchar(255) DEFAULT NULL,
  `org_id` bigint DEFAULT NULL COMMENT '所属机构，总行角色为空',
  `role` varchar(24) NOT NULL COMMENT 'BRANCH_BIDDER/HQ_ADMIN',
  `job_title` varchar(64) DEFAULT NULL COMMENT '职务',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_wecom` (`wecom_userid`),
  UNIQUE KEY `uk_user_username` (`username`),
  KEY `idx_user_org` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';
