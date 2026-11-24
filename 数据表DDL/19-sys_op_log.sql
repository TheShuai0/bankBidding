-- ============================================================
-- 表：sys_op_log（操作日志）
-- 用途：管理端关键操作留痕
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `sys_op_log` (
  `id` bigint NOT NULL,
  `season_id` bigint DEFAULT NULL,
  `action` varchar(48) NOT NULL COMMENT 'CLASS_CHANGE/WITHDRAW/PUBLIC_CANCEL/...',
  `target` varchar(96) DEFAULT NULL COMMENT '对象，如 机构#2 第二轮',
  `detail` text COMMENT '变更前后值/原因',
  `operator_id` bigint DEFAULT NULL,
  `operator_name` varchar(64) DEFAULT NULL,
  `op_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_log_season` (`season_id`,`op_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志';
