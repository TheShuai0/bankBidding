-- ============================================================
-- 表：biz_alloc_target（支行分配目标）
-- 用途：总行下达给每家支行的分配目标（按轮次/指标）
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_alloc_target` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL DEFAULT '1',
  `org_id` bigint NOT NULL,
  `metric_code` varchar(24) NOT NULL,
  `alloc_value` bigint NOT NULL COMMENT '分配目标（万元），须为 1,000 的整数倍',
  `cap_coef` decimal(4,1) DEFAULT NULL COMMENT '本机构累计加投上限系数，NULL 取轮次全局值',
  `status` varchar(16) NOT NULL DEFAULT 'NOT_ISSUED' COMMENT 'NOT_ISSUED/ISSUED/WITHDRAWN',
  `issue_time` datetime DEFAULT NULL,
  `issuer` varchar(64) DEFAULT NULL,
  `withdraw_reason` varchar(255) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alloc_round` (`season_id`,`round_no`,`org_id`,`metric_code`),
  KEY `idx_alloc_season` (`season_id`),
  KEY `idx_alloc_season_round` (`season_id`,`round_no`,`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支行分配目标';
