-- =====================================================================
--  V0.8 数据修正：演示赛季的分配目标补齐到每一轮
--  背景：V6 把历史分配目标统一落到 round_no = 1，而新 UI 的轮次卡片会显示
--        「该轮已配置机构数 / 目标合计」。演示赛季有 3 轮，若只有第 1 轮有数据，
--        第 2、3 轮会显示「未配置」，与「每轮都能配置目标」的语义不符。
--  做法：把第 1 轮那套目标复制到第 2、3 轮（同数值、状态 ISSUED）；NOT EXISTS 保证幂等。
--  id 规则：2000000 + 轮次 * 10000 + 序号，避免与既有雪花 ID（101~136 等）冲突。
-- =====================================================================

INSERT INTO biz_alloc_target
    (id, season_id, round_no, org_id, metric_code, alloc_value, cap_coef, status, issue_time, issuer)
SELECT 2000000 + r.rn * 10000 + a.seq, a.season_id, r.rn, a.org_id, a.metric_code,
       a.alloc_value, a.cap_coef, a.status, a.issue_time, a.issuer
FROM (SELECT a2.*, ROW_NUMBER() OVER (ORDER BY a2.org_id, a2.metric_code) AS seq
      FROM biz_alloc_target a2
      WHERE a2.season_id = 1 AND a2.round_no = 1) a
JOIN (SELECT 2 AS rn UNION ALL SELECT 3 AS rn) r
WHERE NOT EXISTS (SELECT 1 FROM biz_alloc_target t
                  WHERE t.season_id = a.season_id
                    AND t.round_no = r.rn
                    AND t.org_id = a.org_id
                    AND t.metric_code = a.metric_code);
