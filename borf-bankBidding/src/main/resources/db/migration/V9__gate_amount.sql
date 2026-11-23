-- =====================================================================
-- V9 · 晋级门槛由「分数」改为「万元」（按 本赛季 × 轮次 × 机构类别 × 指标 配置）
-- 例：第 1 轮进第 2 轮，A 类支行「存款日均新增」需 ≥ 1,500 万元
-- =====================================================================
RENAME TABLE biz_gate_score TO biz_gate_amount;

ALTER TABLE biz_gate_amount
  CHANGE COLUMN score amount DECIMAL(12, 2) NOT NULL COMMENT '晋级门槛（万元）';

ALTER TABLE biz_gate_amount COMMENT = '晋级门槛（万元）';