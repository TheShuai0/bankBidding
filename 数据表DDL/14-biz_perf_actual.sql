-- ============================================================
-- 表：biz_perf_actual（实绩）
-- 用途：赛季结束后的实际完成值，用于计分
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_perf_actual` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `metric_code` varchar(24) NOT NULL,
  `period_start` date NOT NULL COMMENT '统计区间起',
  `period_end` date NOT NULL COMMENT '统计区间止',
  `actual_value` bigint NOT NULL COMMENT '日均新增实绩（万元）',
  `fetch_time` datetime NOT NULL COMMENT '取数时点，口径固定标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf` (`season_id`,`org_id`,`metric_code`,`period_start`,`period_end`),
  KEY `idx_perf_season` (`season_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实绩';
