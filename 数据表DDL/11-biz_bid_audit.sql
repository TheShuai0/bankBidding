-- ============================================================
-- 表：biz_bid_audit（竞标审核记录）
-- 用途：申报的审核动作留痕（提交/撤回/退回）
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_bid_audit` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL,
  `org_id` bigint NOT NULL,
  `result` varchar(16) NOT NULL COMMENT 'PASS/REJECT',
  `remark` varchar(255) DEFAULT NULL,
  `auditor_id` bigint DEFAULT NULL,
  `auditor_name` varchar(64) DEFAULT NULL,
  `audit_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_audit` (`season_id`,`round_no`,`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='竞标审核记录';
