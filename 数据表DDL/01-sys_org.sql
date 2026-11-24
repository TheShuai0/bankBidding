-- ============================================================
-- 表：sys_org（机构（支行/部门））
-- 用途：27 家支行 + 总行；org_class 决定 A/B/C 分类，用于门槛与档位
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `sys_org` (
  `id` bigint NOT NULL,
  `org_code` varchar(32) NOT NULL COMMENT '机构编码',
  `name` varchar(64) NOT NULL COMMENT '机构全称',
  `short_name` varchar(32) DEFAULT NULL COMMENT '机构简称',
  `org_level` varchar(32) DEFAULT NULL COMMENT '机构级别，如 一级支行',
  `org_class` char(1) DEFAULT NULL COMMENT 'A/B/C，决定晋级门槛',
  `class_update_time` datetime DEFAULT NULL COMMENT '类别最近调整时间（留痕）',
  `wecom_dept_id` bigint DEFAULT NULL COMMENT '企微部门ID',
  `sort` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_org_code` (`org_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='机构';
