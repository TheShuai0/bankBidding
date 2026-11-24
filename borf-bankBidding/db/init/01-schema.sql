-- ============================================================
-- 支行竞标系统 · 建表脚本（离线部署用，替代原 Flyway 迁移）
-- 目标库：MySQL 8.0（utf8mb4），默认库名 labor_bid
-- 内容：19 张业务表的最终结构，按依赖顺序排列
-- 用法：mysql -h<主机> -u<用户> -p <库名> < 01-schema.sql
-- 注意：脚本以 DROP TABLE IF EXISTS 开头，会清空同名表，只能对空库/废弃库执行
-- 数据：需要示例/历史数据时，另执行 数据表数据\all-data.sql
-- ============================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ------------------------------------------------------------
-- sys_org
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `sys_org`;
CREATE TABLE `sys_org` (
  `id` bigint NOT NULL,
  `org_code` varchar(32) NOT NULL COMMENT '机构编码',
  `name` varchar(64) NOT NULL COMMENT '机构全称',
  `short_name` varchar(32) DEFAULT NULL COMMENT '机构简称',
  `org_level` varchar(32) DEFAULT NULL COMMENT '机构级别，如 一级支行',
  `org_class` char(1) DEFAULT NULL COMMENT 'A/B/C，决定晋级门槛',
  `class_update_time` datetime DEFAULT NULL COMMENT '类别最近调整时间（留痕）',
  `wecom_dept_id` bigint DEFAULT NULL COMMENT '企微部门ID',
  `sort` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_org_code` (`org_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='机构';

-- ------------------------------------------------------------
-- sys_user
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL,
  `username` varchar(64) DEFAULT NULL COMMENT '登录账号',
  `password_hash` varchar(200) DEFAULT NULL COMMENT 'PBKDF2 口令哈希',
  `wecom_userid` varchar(64) DEFAULT NULL COMMENT '企业微信 userid（可选）',
  `name` varchar(64) NOT NULL,
  `avatar` varchar(255) DEFAULT NULL,
  `org_id` bigint DEFAULT NULL COMMENT '所属机构，总行角色为空',
  `role` varchar(24) NOT NULL COMMENT 'BRANCH_BIDDER/HQ_ADMIN',
  `job_title` varchar(64) DEFAULT NULL COMMENT '职务',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_wecom` (`wecom_userid`),
  UNIQUE KEY `uk_user_username` (`username`),
  KEY `idx_user_org` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';

-- ------------------------------------------------------------
-- sys_season
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `sys_season`;
CREATE TABLE `sys_season` (
  `id` bigint NOT NULL COMMENT '主键',
  `code` varchar(32) NOT NULL COMMENT '赛季编码，如 2026',
  `name` varchar(96) NOT NULL COMMENT '赛季名称',
  `status` varchar(16) NOT NULL COMMENT 'DRAFT/RUNNING/FINISHED',
  `start_date` date DEFAULT NULL COMMENT '开始日期',
  `end_date` date DEFAULT NULL COMMENT '结束日期',
  `score_status` varchar(16) DEFAULT NULL COMMENT 'NULL/CALCULATED/PUBLISHED',
  `score_calc_time` datetime DEFAULT NULL,
  `score_publish_time` datetime DEFAULT NULL,
  `score_withdraw_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_season_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='赛季';

-- ------------------------------------------------------------
-- sys_season_org
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `sys_season_org`;
CREATE TABLE `sys_season_org` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `sort` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_season_org` (`season_id`,`org_id`),
  KEY `idx_season_org_season` (`season_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='赛季参与行社';

-- ------------------------------------------------------------
-- biz_round
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_round`;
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

-- ------------------------------------------------------------
-- biz_metric
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_metric`;
CREATE TABLE `biz_metric` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `code` varchar(24) NOT NULL COMMENT 'DEP/LOAN/WLTH',
  `name` varchar(64) NOT NULL COMMENT '存款日均新增',
  `unit` varchar(8) NOT NULL DEFAULT '万元',
  `weight` decimal(6,4) NOT NULL DEFAULT '0.3333' COMMENT '计分权重，按权重和归一',
  `color` varchar(16) NOT NULL DEFAULT '#036db8',
  `sort` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_metric` (`season_id`,`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='竞标指标配置';

-- ------------------------------------------------------------
-- biz_tier
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_tier`;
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

-- ------------------------------------------------------------
-- biz_gate_amount
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_gate_amount`;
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

-- ------------------------------------------------------------
-- biz_alloc_target
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_alloc_target`;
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

-- ------------------------------------------------------------
-- biz_bid
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_bid`;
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

-- ------------------------------------------------------------
-- biz_bid_audit
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_bid_audit`;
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

-- ------------------------------------------------------------
-- biz_public
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_public`;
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

-- ------------------------------------------------------------
-- biz_round_skip
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_round_skip`;
CREATE TABLE `biz_round_skip` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `round_no` int NOT NULL,
  `org_id` bigint NOT NULL,
  `skip_time` datetime NOT NULL,
  `skip_user_name` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skip` (`season_id`,`round_no`,`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='本轮不参与标记';

-- ------------------------------------------------------------
-- biz_perf_actual
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_perf_actual`;
CREATE TABLE `biz_perf_actual` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `metric_code` varchar(24) NOT NULL,
  `period_start` date NOT NULL COMMENT '统计区间起',
  `period_end` date NOT NULL COMMENT '统计区间止',
  `actual_value` bigint NOT NULL COMMENT '日均新增实绩（万元）',
  `fetch_time` datetime NOT NULL COMMENT '取数时点，口径固定标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perf` (`season_id`,`org_id`,`metric_code`,`period_start`,`period_end`),
  KEY `idx_perf_season` (`season_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实绩';

-- ------------------------------------------------------------
-- biz_score
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_score`;
CREATE TABLE `biz_score` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `metric_code` varchar(24) NOT NULL,
  `class_code` char(1) DEFAULT NULL,
  `alloc_value` bigint NOT NULL,
  `cum_value` bigint NOT NULL,
  `target_value` bigint NOT NULL COMMENT '= alloc + cum',
  `actual_value` bigint NOT NULL,
  `gate_value` bigint NOT NULL COMMENT '本类首轮门槛',
  `q_value` decimal(8,4) NOT NULL COMMENT 'cum / gate',
  `tier_code` varchar(16) NOT NULL,
  `base_score` decimal(8,2) NOT NULL,
  `coef` decimal(4,2) NOT NULL,
  `score` decimal(10,4) NOT NULL COMMENT '基本分 × 实绩 ÷ 分配目标 × 系数',
  `calc_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score` (`season_id`,`org_id`,`metric_code`),
  KEY `idx_score_season` (`season_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计分明细';

-- ------------------------------------------------------------
-- biz_score_org
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_score_org`;
CREATE TABLE `biz_score_org` (
  `id` bigint NOT NULL,
  `season_id` bigint NOT NULL,
  `org_id` bigint NOT NULL,
  `total_score` decimal(10,4) NOT NULL COMMENT '三项加权得分',
  `rank_no` int NOT NULL,
  `calc_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score_org` (`season_id`,`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='机构总得分与排名';

-- ------------------------------------------------------------
-- biz_incentive_fee
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_incentive_fee`;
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

-- ------------------------------------------------------------
-- biz_notice
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `biz_notice`;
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

-- ------------------------------------------------------------
-- sys_op_log
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `sys_op_log`;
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

SET FOREIGN_KEY_CHECKS = 1;
