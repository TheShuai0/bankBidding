-- ============================================================
-- 表：biz_incentive_fee（激励费用）
-- 用途：赛季激励费用池，按申报量分摊到支行（含单家上限）
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_incentive_fee` (
  `id` bigint NOT NULL COMMENT '主键',
  `season_id` bigint NOT NULL COMMENT '赛季',
  `round_no` int NOT NULL COMMENT '轮次',
  `metric_code` varchar(16) NOT NULL COMMENT '指标编码',
  `amount` decimal(14,2) NOT NULL DEFAULT '0.00' COMMENT '该轮该指标的奖励费（元）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incentive_fee` (`season_id`,`round_no`,`metric_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='激励费用';
