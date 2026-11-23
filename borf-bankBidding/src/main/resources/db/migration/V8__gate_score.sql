-- =====================================================================
-- V8 · 晋级门槛分数（按 赛季 × 轮次 × 机构类别 × 指标 配置「多少分可进下一轮」）
-- 例：第 1 轮进第 2 轮，A 类支行「存款日均新增」需 ≥ 120 分
-- =====================================================================
CREATE TABLE IF NOT EXISTS biz_gate_score (
  id           BIGINT       NOT NULL COMMENT '主键',
  season_id    BIGINT       NOT NULL COMMENT '赛季',
  round_no     INT          NOT NULL COMMENT '轮次（本轮，晋级到 round_no+1）',
  org_class    VARCHAR(2)   NOT NULL COMMENT '机构类别 A/B/C',
  metric_code  VARCHAR(16)  NOT NULL COMMENT '指标编码',
  score        DECIMAL(10,2) NOT NULL COMMENT '晋级门槛分数',
  create_time  DATETIME     DEFAULT CURRENT_TIMESTAMP,
  update_time  DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_gate_score (season_id, round_no, org_class, metric_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '晋级门槛分数';