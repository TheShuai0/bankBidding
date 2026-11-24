-- ============================================================
-- 表：biz_score_org（机构总得分与排名）
-- 用途：实绩计分：机构总分与名次
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_score_org` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `total_score` decimal(10,4) NOT NULL COMMENT '三项加权得分',
  `rank_no` int NOT NULL,
  `calc_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score_org` (`season_id`,`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='机构总得分与排名';
