-- ============================================================
-- 表：sys_season_org（赛季参与行社）
-- 用途：某赛季有哪些机构参与（发布赛季时生成）
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `sys_season_org` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `sort` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_season_org` (`season_id`,`org_id`),
  KEY `idx_season_org_season` (`season_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='赛季参与行社';
