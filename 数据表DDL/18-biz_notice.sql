-- ============================================================
-- 表：biz_notice（公告）
-- 用途：首页公告/通知
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_notice` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int DEFAULT NULL,
  `title` varchar(128) NOT NULL,
  `content` text,
  `publisher` varchar(64) DEFAULT NULL,
  `publish_time` datetime NOT NULL,
  `sort` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_notice_season` (`season_id`,`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告';
