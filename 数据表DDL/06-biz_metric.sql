-- ============================================================
-- 表：biz_metric（竞标指标配置）
-- 用途：赛季下可配置的指标（存款/贷款/财富，可增删），含简称与排序
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_metric` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `code` varchar(24) NOT NULL COMMENT 'DEP/LOAN/WLTH',
  `name` varchar(64) NOT NULL COMMENT '存款日均新增',
  `unit` varchar(8) NOT NULL DEFAULT '万元',
  `weight` decimal(6,4) NOT NULL DEFAULT '0.3333' COMMENT '计分权重，按权重和归一',
  `color` varchar(16) NOT NULL DEFAULT '#036db8',
  `sort` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_metric` (`season_id`,`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='竞标指标配置';
