-- ============================================================
-- 表：biz_public（竞标结果公示）
-- 用途：按轮次公示排名与结果，供大屏/公示页读取
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_public` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL,
  `status` varchar(16) NOT NULL COMMENT 'PUBLISHING/PUBLISHED/CANCELED',
  `public_time` datetime DEFAULT NULL,
  `public_by` varchar(64) DEFAULT NULL,
  `cancel_time` datetime DEFAULT NULL,
  `cancel_reason` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_public` (`season_id`,`round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='竞标结果公示';
