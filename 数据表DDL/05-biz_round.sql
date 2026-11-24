-- ============================================================
-- 表：biz_round（竞标轮次）
-- 用途：赛季下的 3 个轮次：起止时间、步长、状态
-- 说明：以下 DDL 由 SHOW CREATE TABLE 导出（含索引、注释、字符集）
--       来源库：labor_bid  MySQL 8.0
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE `biz_round` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL COMMENT '1/2/3',
  `name` varchar(24) NOT NULL COMMENT '第一轮',
  `status` varchar(16) NOT NULL COMMENT 'NOT_STARTED/RUNNING/CLOSED/PUBLISHED',
  `step_value` bigint NOT NULL DEFAULT '1000' COMMENT '本轮步长（万元）',
  `gate_a` bigint DEFAULT NULL COMMENT 'A 类晋级门槛（万元），NULL=终轮不设',
  `gate_b` bigint DEFAULT NULL COMMENT 'B 类晋级门槛',
  `gate_c` bigint DEFAULT NULL COMMENT 'C 类晋级门槛',
  `cap_coef` decimal(4,1) NOT NULL DEFAULT '1.0' COMMENT '累计加投上限系数（全局默认）',
  `gate_published` tinyint NOT NULL DEFAULT '1' COMMENT '门槛配置是否已发布',
  `start_time` datetime DEFAULT NULL,
  `deadline_at` datetime DEFAULT NULL COMMENT '申报截止',
  `audit_time` datetime DEFAULT NULL COMMENT '审核完成时间',
  `public_time` datetime DEFAULT NULL COMMENT '公示时间',
  `sort` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_round` (`season_id`,`round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='竞标轮次';
