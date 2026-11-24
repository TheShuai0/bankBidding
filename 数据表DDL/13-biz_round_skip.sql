-- ============================================================
-- 表：biz_round_skip（本轮不参与标记）
-- 用途：支行标记某轮不参与竞标
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_round_skip` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL,
  `org_id` bigint NOT NULL,
  `skip_time` datetime NOT NULL,
  `skip_user_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skip` (`season_id`,`round_no`,`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='本轮不参与标记';
