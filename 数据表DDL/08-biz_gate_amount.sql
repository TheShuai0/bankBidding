-- ============================================================
-- 表：biz_gate_amount（晋级门槛（万元））
-- 用途：第 N 轮 × 支行分类 × 指标 的晋级门槛金额
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_gate_amount` (
  `id` bigint NOT NULL COMMENT '主键',
  `season_id` bigint NOT NULL COMMENT '赛季',
  `round_no` int NOT NULL COMMENT '轮次（本轮，晋级到 round_no+1）',
  `org_class` varchar(2) NOT NULL COMMENT '机构类别 A/B/C',
  `metric_code` varchar(16) NOT NULL COMMENT '指标编码',
  `amount` decimal(12,2) NOT NULL COMMENT '晋级门槛（万元）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_gate_score` (`season_id`,`round_no`,`org_class`,`metric_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='晋级门槛（万元）';
