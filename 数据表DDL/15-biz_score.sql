-- ============================================================
-- 表：biz_score（计分明细）
-- 用途：实绩计分：每机构每指标的得分明细
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_score` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `metric_code` varchar(24) NOT NULL,
  `class_code` char(1) DEFAULT NULL,
  `alloc_value` bigint NOT NULL,
  `cum_value` bigint NOT NULL,
  `target_value` bigint NOT NULL COMMENT '= alloc + cum',
  `actual_value` bigint NOT NULL,
  `gate_value` bigint NOT NULL COMMENT '本类首轮门槛',
  `q_value` decimal(8,4) NOT NULL COMMENT 'cum / gate',
  `tier_code` varchar(16) NOT NULL,
  `base_score` decimal(8,2) NOT NULL,
  `coef` decimal(4,2) NOT NULL,
  `score` decimal(10,4) NOT NULL COMMENT '基本分 × 实绩 ÷ 分配目标 × 系数',
  `calc_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score` (`season_id`,`org_id`,`metric_code`),
  KEY `idx_score_season` (`season_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计分明细';
