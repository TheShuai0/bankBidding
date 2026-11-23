-- =====================================================================
-- 劳动竞赛竞标 · 企微小程序  初始化脚本  【V0.5 数据模型】
-- 口径（V1.3 PRD）：
--   1) 金额单位一律「整数万元」(bigint)，禁止浮点；
--   2) 总行下达「分配目标」alloc（保底线），支行申报「本轮竞标量」add（增量），
--      累计竞标量 cum = Σ add，申报目标 target = alloc + cum；
--   3) 步长按轮次配置（1,000 / 500 / 200），竞标量 = k × 当轮步长（k ≥ 1）；
--   4) 晋级门槛按「轮次 × 机构类别」配置，判定主体是单项指标（某项达标该项晋级）；
--   5) 档位 Q = 累计竞标量 ÷ 本类别首轮门槛；
--   6) 机构类别 A/B/C 由后台维护，赛季与轮次开始时快照。
-- 时区：Asia/Shanghai
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. 赛季（+ 计分状态）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_season (
  id                  BIGINT       NOT NULL COMMENT '主键',
  code                VARCHAR(32)  NOT NULL COMMENT '赛季编码，如 2026',
  name                VARCHAR(96)  NOT NULL COMMENT '赛季名称',
  status              VARCHAR(16)  NOT NULL COMMENT 'DRAFT/RUNNING/FINISHED',
  start_date          DATE         NULL COMMENT '开始日期',
  end_date            DATE         NULL COMMENT '结束日期',
  score_status        VARCHAR(16)  NULL COMMENT 'NULL/CALCULATED/PUBLISHED',
  score_calc_time     DATETIME     NULL,
  score_publish_time  DATETIME     NULL,
  score_withdraw_time DATETIME     NULL,
  create_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted             TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_season_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='赛季';

-- ---------------------------------------------------------------------
-- 2. 机构（+ 类别 A/B/C，后台维护）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_org (
  id               BIGINT      NOT NULL,
  org_code         VARCHAR(32) NOT NULL COMMENT '机构编码',
  name             VARCHAR(64) NOT NULL COMMENT '机构全称',
  short_name       VARCHAR(32) NULL     COMMENT '机构简称',
  area             VARCHAR(64) NULL     COMMENT '所属区域',
  org_level        VARCHAR(32) NULL     COMMENT '机构级别，如 一级支行',
  org_class        CHAR(1)     NULL     COMMENT 'A/B/C，决定晋级门槛',
  class_update_time DATETIME   NULL     COMMENT '类别最近调整时间（留痕）',
  wecom_dept_id    BIGINT      NULL     COMMENT '企微部门ID',
  sort             INT         NOT NULL DEFAULT 0,
  create_time      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted          TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_org_code (org_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='机构';

-- ---------------------------------------------------------------------
-- 3. 用户（角色由后端判定，前端不可自选）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_user (
  id            BIGINT      NOT NULL,
  wecom_userid  VARCHAR(64) NOT NULL COMMENT '企微 userid',
  name          VARCHAR(64) NOT NULL,
  avatar        VARCHAR(255) NULL,
  org_id        BIGINT      NULL COMMENT '所属机构，总行角色为空',
  role          VARCHAR(24) NOT NULL COMMENT 'BRANCH_BIDDER/HQ_ADMIN/HQ_LEADER',
  job_title     VARCHAR(64) NULL COMMENT '职务',
  status        TINYINT     NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_wecom (wecom_userid),
  KEY idx_user_org (org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

-- ---------------------------------------------------------------------
-- 4. 指标（编码 DEP/LOAN/WLTH；步长移到轮次配置）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_metric (
  id          BIGINT       NOT NULL,
  season_id   BIGINT       NOT NULL,
  code        VARCHAR(24)  NOT NULL COMMENT 'DEP/LOAN/WLTH',
  name        VARCHAR(64)  NOT NULL COMMENT '存款日均新增',
  short_name  VARCHAR(16)  NOT NULL COMMENT '存款',
  unit        VARCHAR(8)   NOT NULL DEFAULT '万元',
  weight      DECIMAL(6,4) NOT NULL DEFAULT 0.3333 COMMENT '计分权重，按权重和归一',
  color       VARCHAR(16)  NOT NULL DEFAULT '#036db8',
  sort        INT          NOT NULL DEFAULT 0,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_metric (season_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='竞标指标配置';

-- ---------------------------------------------------------------------
-- 5. 档位与基本分（阈值是 Q = 累计竞标量 ÷ 本类首轮门槛）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_tier (
  id          BIGINT       NOT NULL,
  season_id   BIGINT       NOT NULL,
  code        VARCHAR(16)  NOT NULL COMMENT 'P1..P4',
  name        VARCHAR(24)  NOT NULL COMMENT '保底档',
  min_q       DECIMAL(6,4) NOT NULL COMMENT '含',
  max_q       DECIMAL(6,4) NULL     COMMENT '不含，NULL=无上限',
  base_score  DECIMAL(8,2) NOT NULL COMMENT '档位基本分',
  coef_hit    DECIMAL(4,2) NOT NULL DEFAULT 1.00 COMMENT '实绩 ≥ 申报目标',
  coef_base   DECIMAL(4,2) NOT NULL DEFAULT 0.85 COMMENT '分配目标 ≤ 实绩 < 申报目标',
  coef_below  DECIMAL(4,2) NOT NULL DEFAULT 0.60 COMMENT '实绩 < 分配目标',
  tag_class   VARCHAR(16)  NOT NULL DEFAULT 'gray' COMMENT 'gray/blue/deep/red',
  sort        INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tier (season_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='档位配置';

-- ---------------------------------------------------------------------
-- 6. 轮次（步长与 A/B/C 晋级门槛按轮配置；终轮门槛为空）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_round (
  id             BIGINT       NOT NULL,
  season_id      BIGINT       NOT NULL,
  round_no       INT          NOT NULL COMMENT '1/2/3',
  name           VARCHAR(24)  NOT NULL COMMENT '第一轮',
  status         VARCHAR(16)  NOT NULL COMMENT 'NOT_STARTED/RUNNING/CLOSED/PUBLISHED',
  step_value     BIGINT       NOT NULL DEFAULT 1000 COMMENT '本轮步长（万元）',
  gate_a         BIGINT       NULL COMMENT 'A 类晋级门槛（万元），NULL=终轮不设',
  gate_b         BIGINT       NULL COMMENT 'B 类晋级门槛',
  gate_c         BIGINT       NULL COMMENT 'C 类晋级门槛',
  cap_coef       DECIMAL(4,1) NOT NULL DEFAULT 1.0 COMMENT '累计加投上限系数（全局默认）',
  gate_published TINYINT      NOT NULL DEFAULT 1 COMMENT '门槛配置是否已发布',
  start_time     DATETIME     NULL,
  deadline_at    DATETIME     NULL COMMENT '申报截止',
  audit_time     DATETIME     NULL COMMENT '审核完成时间',
  public_time    DATETIME     NULL COMMENT '公示时间',
  sort           INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_round (season_id, round_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='竞标轮次';

-- ---------------------------------------------------------------------
-- 7. 分配目标（总行下发，逐机构逐指标；含下发/撤回状态）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_alloc_target (
  id          BIGINT       NOT NULL,
  season_id   BIGINT       NOT NULL,
  org_id      BIGINT       NOT NULL,
  metric_code VARCHAR(24)  NOT NULL,
  alloc_value BIGINT       NOT NULL COMMENT '分配目标（万元），须为 1,000 的整数倍',
  cap_coef    DECIMAL(4,1) NULL     COMMENT '本机构累计加投上限系数，NULL 取轮次全局值',
  status      VARCHAR(16)  NOT NULL DEFAULT 'NOT_ISSUED' COMMENT 'NOT_ISSUED/ISSUED/WITHDRAWN',
  issue_time  DATETIME     NULL,
  issuer      VARCHAR(64)  NULL,
  withdraw_reason VARCHAR(255) NULL,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_alloc (season_id, org_id, metric_code),
  KEY idx_alloc_season (season_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支行分配目标';

-- ---------------------------------------------------------------------
-- 8. 竞标申报（每轮每项一行；add_value = 本轮新增竞标量）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_bid (
  id                BIGINT        NOT NULL,
  season_id         BIGINT        NOT NULL,
  round_no          INT           NOT NULL,
  org_id            BIGINT        NOT NULL,
  metric_code       VARCHAR(24)   NOT NULL,
  alloc_snapshot    BIGINT        NOT NULL COMMENT '快照：申报时的分配目标',
  class_snapshot    CHAR(1)       NULL     COMMENT '快照：申报时的机构类别',
  gate_snapshot     BIGINT        NULL     COMMENT '快照：本轮该类别晋级门槛',
  add_value         BIGINT        NOT NULL COMMENT '本轮竞标量（增量，万元）',
  cum_value         BIGINT        NOT NULL COMMENT '截至本轮的累计竞标量（含本轮）',
  steps             INT           NOT NULL COMMENT '本轮步数 = add / 本轮步长',
  status            VARCHAR(16)   NOT NULL COMMENT 'DRAFT/SUBMITTED/AUDIT_PASS/AUDIT_REJECT',
  submit_time       DATETIME      NULL,
  submit_user_id    BIGINT        NULL,
  submit_user_name  VARCHAR(64)   NULL,
  request_id        VARCHAR(64)   NULL COMMENT '前端幂等键',
  create_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted           TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_bid (season_id, round_no, org_id, metric_code),
  KEY idx_bid_org (season_id, org_id),
  KEY idx_bid_round (season_id, round_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='竞标申报';

-- ---------------------------------------------------------------------
-- 9. 本轮不参与（一机构一轮一条）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_round_skip (
  id             BIGINT      NOT NULL,
  season_id      BIGINT      NOT NULL,
  round_no       INT         NOT NULL,
  org_id         BIGINT      NOT NULL,
  skip_time      DATETIME    NOT NULL,
  skip_user_name VARCHAR(64) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_skip (season_id, round_no, org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本轮不参与标记';

-- ---------------------------------------------------------------------
-- 10. 审核记录（按 机构+轮次 整组）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_bid_audit (
  id           BIGINT       NOT NULL,
  season_id    BIGINT       NOT NULL,
  round_no     INT          NOT NULL,
  org_id       BIGINT       NOT NULL,
  result       VARCHAR(16)  NOT NULL COMMENT 'PASS/REJECT',
  remark       VARCHAR(255) NULL,
  auditor_id   BIGINT       NULL,
  auditor_name VARCHAR(64)  NULL,
  audit_time   DATETIME     NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_audit (season_id, round_no, org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='竞标审核记录';

-- ---------------------------------------------------------------------
-- 11. 公示
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_public (
  id          BIGINT       NOT NULL,
  season_id   BIGINT       NOT NULL,
  round_no    INT          NOT NULL,
  status      VARCHAR(16)  NOT NULL COMMENT 'PUBLISHING/PUBLISHED/CANCELED',
  public_time DATETIME     NULL,
  public_by   VARCHAR(64)  NULL,
  cancel_time DATETIME     NULL,
  cancel_reason VARCHAR(255) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_public (season_id, round_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='竞标结果公示';

-- ---------------------------------------------------------------------
-- 12. 公告
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_notice (
  id           BIGINT       NOT NULL,
  season_id    BIGINT       NOT NULL,
  round_no     INT          NULL,
  title        VARCHAR(128) NOT NULL,
  content      TEXT         NULL,
  publisher    VARCHAR(64)  NULL,
  publish_time DATETIME     NOT NULL,
  sort         INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_notice_season (season_id, publish_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告';

-- ---------------------------------------------------------------------
-- 13. 实绩（计分取数；同一统计区间只留一个取数时点）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_perf_actual (
  id           BIGINT      NOT NULL,
  season_id    BIGINT      NOT NULL,
  org_id       BIGINT      NOT NULL,
  metric_code  VARCHAR(24) NOT NULL,
  period_start DATE        NOT NULL COMMENT '统计区间起',
  period_end   DATE        NOT NULL COMMENT '统计区间止',
  actual_value BIGINT      NOT NULL COMMENT '日均新增实绩（万元）',
  fetch_time   DATETIME    NOT NULL COMMENT '取数时点，口径固定标识',
  PRIMARY KEY (id),
  UNIQUE KEY uk_perf (season_id, org_id, metric_code, period_start, period_end),
  KEY idx_perf_season (season_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实绩';

-- ---------------------------------------------------------------------
-- 14. 计分明细（逐指标）与机构总分
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_score (
  id           BIGINT        NOT NULL,
  season_id    BIGINT        NOT NULL,
  org_id       BIGINT        NOT NULL,
  metric_code  VARCHAR(24)   NOT NULL,
  class_code   CHAR(1)       NULL,
  alloc_value  BIGINT        NOT NULL,
  cum_value    BIGINT        NOT NULL,
  target_value BIGINT        NOT NULL COMMENT '= alloc + cum',
  actual_value BIGINT        NOT NULL,
  gate_value   BIGINT        NOT NULL COMMENT '本类首轮门槛',
  q_value      DECIMAL(8,4)  NOT NULL COMMENT 'cum / gate',
  tier_code    VARCHAR(16)   NOT NULL,
  base_score   DECIMAL(8,2)  NOT NULL,
  coef         DECIMAL(4,2)  NOT NULL,
  score        DECIMAL(10,4) NOT NULL COMMENT '基本分 × 实绩 ÷ 分配目标 × 系数',
  calc_time    DATETIME      NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_score (season_id, org_id, metric_code),
  KEY idx_score_season (season_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='计分明细';

CREATE TABLE IF NOT EXISTS biz_score_org (
  id          BIGINT        NOT NULL,
  season_id   BIGINT        NOT NULL,
  org_id      BIGINT        NOT NULL,
  total_score DECIMAL(10,4) NOT NULL COMMENT '三项加权得分',
  rank_no     INT           NOT NULL,
  calc_time   DATETIME      NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_score_org (season_id, org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='机构总得分与排名';

-- ---------------------------------------------------------------------
-- 15. 操作日志（类别调整、撤回、公示撤销等敏感操作留痕）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_op_log (
  id            BIGINT       NOT NULL,
  season_id     BIGINT       NULL,
  action        VARCHAR(48)  NOT NULL COMMENT 'CLASS_CHANGE/WITHDRAW/PUBLIC_CANCEL/...',
  target        VARCHAR(96)  NULL     COMMENT '对象，如 机构#2 第二轮',
  detail        TEXT         NULL     COMMENT '变更前后值/原因',
  operator_id   BIGINT       NULL,
  operator_name VARCHAR(64)  NULL,
  op_time       DATETIME     NOT NULL,
  PRIMARY KEY (id),
  KEY idx_log_season (season_id, op_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志';