-- ============================================================
-- 表：sys_season（赛季）
-- 用途：一年一季（如 2027），状态 DRAFT/RUNNING/FINISHED
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `sys_season` (
  `id` bigint NOT NULL COMMENT '主键',
  `code` varchar(32) NOT NULL COMMENT '赛季编码，如 2026',
  `name` varchar(96) NOT NULL COMMENT '赛季名称',
  `status` varchar(16) NOT NULL COMMENT 'DRAFT/RUNNING/FINISHED',
  `start_date` date DEFAULT NULL COMMENT '开始日期',
  `end_date` date DEFAULT NULL COMMENT '结束日期',
  `score_status` varchar(16) DEFAULT NULL COMMENT 'NULL/CALCULATED/PUBLISHED',
  `score_calc_time` datetime DEFAULT NULL,
  `score_publish_time` datetime DEFAULT NULL,
  `score_withdraw_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_season_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='赛季';
