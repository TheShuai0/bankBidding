-- =====================================================================
-- V10 · 激励费用（按 赛季 × 轮次 × 指标 设定该轮该指标的奖励费，单位元）
-- 支行按「本行本轮该项竞标量 ÷ 全行本轮该项竞标量」分摊
-- =====================================================================
CREATE TABLE IF NOT EXISTS biz_incentive_fee (
  id          BIGINT        NOT NULL COMMENT '主键',
  season_id   BIGINT        NOT NULL COMMENT '赛季',
  round_no    INT           NOT NULL COMMENT '轮次',
  metric_code VARCHAR(16)   NOT NULL COMMENT '指标编码',
  amount      DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '该轮该指标的奖励费（元）',
  create_time DATETIME      DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_incentive_fee (season_id, round_no, metric_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '激励费用';