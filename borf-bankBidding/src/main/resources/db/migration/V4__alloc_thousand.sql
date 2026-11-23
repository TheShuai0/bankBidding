-- =====================================================================
--  V0.5 修正：分配目标与竞标快照统一按 1,000 万元取整
--  背景：V2 演示数据里存在 15,600 / 7,800 / 5,600 这类非 1,000 整数倍的分配目标，
--        与「分配目标按 1,000 万元取整」的规则冲突，也让配置页保存被校验拦截。
--  做法：四舍五入到最近的 1,000 万元；已是整数倍的行不变（幂等）。
-- =====================================================================

UPDATE biz_alloc_target
SET alloc_value = ROUND(alloc_value / 1000) * 1000
WHERE alloc_value IS NOT NULL AND alloc_value % 1000 <> 0;

UPDATE biz_bid
SET alloc_snapshot = ROUND(alloc_snapshot / 1000) * 1000
WHERE alloc_snapshot IS NOT NULL AND alloc_snapshot % 1000 <> 0;
