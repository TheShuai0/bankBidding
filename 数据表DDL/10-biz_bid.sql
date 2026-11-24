-- ============================================================
-- 表：biz_bid（竞标申报）
-- 用途：支行每轮每个指标的申报量（核心表）：add_value/累计/状态/提交时间
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_bid` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL,
  `org_id` bigint NOT NULL,
  `metric_code` varchar(24) NOT NULL,
  `alloc_snapshot` bigint NOT NULL COMMENT '快照：申报时的分配目标',
  `class_snapshot` char(1) DEFAULT NULL COMMENT '快照：申报时的机构类别',
  `gate_snapshot` bigint DEFAULT NULL COMMENT '快照：本轮该类别晋级门槛',
  `add_value` bigint NOT NULL COMMENT '本轮竞标量（增量，万元）',
  `cum_value` bigint NOT NULL COMMENT '截至本轮的累计竞标量（含本轮）',
  `steps` int NOT NULL COMMENT '本轮步数 = add / 本轮步长',
  `status` varchar(16) NOT NULL COMMENT 'DRAFT/SUBMITTED/AUDIT_PASS/AUDIT_REJECT',
  `submit_time` datetime DEFAULT NULL,
  `submit_user_id` bigint DEFAULT NULL,
  `submit_user_name` varchar(64) DEFAULT NULL,
  `request_id` varchar(64) DEFAULT NULL COMMENT '前端幂等键',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bid` (`season_id`,`round_no`,`org_id`,`metric_code`),
  KEY `idx_bid_org` (`season_id`,`org_id`),
  KEY `idx_bid_round` (`season_id`,`round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='竞标申报';
