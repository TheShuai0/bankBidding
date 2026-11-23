-- =====================================================================
--  V0.8：分配目标按轮次拆分
--  背景：原来一个赛季只有一套分配目标（机构 × 指标），
--        现在每轮都要能单独配置「机构 × 三项指标」，轮次配置入口并入轮次本身。
--  做法：
--    1) biz_alloc_target 增加 round_no（历史数据一律落到第 1 轮）；
--    2) 唯一键从 (season_id, org_id, metric_code) 调整为
--       (season_id, round_no, org_id, metric_code)，避免一个赛季多轮目标互相冲突；
--    3) 增加 (season_id, round_no, org_id) 索引，供按轮次取矩阵。
-- =====================================================================

ALTER TABLE biz_alloc_target
    ADD COLUMN round_no INT NOT NULL DEFAULT 1 AFTER season_id;

ALTER TABLE biz_alloc_target
    DROP INDEX uk_alloc;

ALTER TABLE biz_alloc_target
    ADD UNIQUE KEY uk_alloc_round (season_id, round_no, org_id, metric_code);

ALTER TABLE biz_alloc_target
    ADD KEY idx_alloc_season_round (season_id, round_no, org_id);
