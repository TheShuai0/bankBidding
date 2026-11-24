-- ============================================================
-- 表：biz_tier（档位配置）
-- 用途：按支行分类 × 指标配置的档位区间与基础分
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_tier` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `code` varchar(16) NOT NULL COMMENT 'P1..P4',
  `name` varchar(24) NOT NULL COMMENT '保底档',
  `min_q` decimal(6,4) NOT NULL COMMENT '含',
  `max_q` decimal(6,4) DEFAULT NULL COMMENT '不含，NULL=无上限',
  `base_score` decimal(8,2) NOT NULL COMMENT '档位基本分',
  `coef_hit` decimal(4,2) NOT NULL DEFAULT '1.00' COMMENT '实绩 ≥ 申报目标',
  `coef_base` decimal(4,2) NOT NULL DEFAULT '0.85' COMMENT '分配目标 ≤ 实绩 < 申报目标',
  `coef_below` decimal(4,2) NOT NULL DEFAULT '0.60' COMMENT '实绩 < 分配目标',
  `tag_class` varchar(16) NOT NULL DEFAULT 'gray' COMMENT 'gray/blue/deep/red',
  `sort` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tier` (`season_id`,`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='档位配置';
