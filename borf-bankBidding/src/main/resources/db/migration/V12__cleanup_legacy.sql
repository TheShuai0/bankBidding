-- =====================================================================
-- V12 · 死代码/半遗留清理
--   1) 彻底移除 HQ_LEADER 角色账号与角色注释（登录映射早已不认它）；
--   2) 清掉历史删除赛季留下的孤儿业务数据（重点：biz_alloc_target 27 行）；
--   3) 修掉公告正文里「累计不超过分配目标 / 审核公示计分」等旧口径。
--
-- 注意：V1/V2 是历史迁移，已应用的库不能改（Flyway 校验会失败），
--       所以账号与文案清理统一放在本迁移里，新建库跑完 V12 后同样是干净口径。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------- 1. HQ_LEADER 彻底删除 ----------
DELETE FROM sys_user WHERE role = 'HQ_LEADER';

ALTER TABLE sys_user
  MODIFY COLUMN role VARCHAR(24) NOT NULL COMMENT 'BRANCH_BIDDER/HQ_ADMIN';

-- ---------- 2. 孤儿业务数据（赛季已物理删除、子表未清） ----------
DELETE a FROM biz_alloc_target a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_round a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_metric a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_gate_amount a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_incentive_fee a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_notice a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_bid a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_bid_audit a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_public a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_round_skip a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_tier a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_perf_actual a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_score a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM biz_score_org a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

DELETE a FROM sys_season_org a
  LEFT JOIN sys_season s ON s.id = a.season_id
 WHERE s.id IS NULL;

-- ---------- 3. 旧口径公告文案 ----------
UPDATE biz_notice
   SET content = REPLACE(content, '累计竞标量不超过本指标分配目标。', '累计竞标量不设上限，可超过分配目标。')
 WHERE content LIKE '%累计竞标量不超过本指标分配目标%';

UPDATE biz_notice
   SET content = REPLACE(content, '累计加投上限为该指标分配目标的 1.0 倍。', '累计竞标量不设上限。')
 WHERE content LIKE '%累计加投上限为该指标分配目标的 1.0 倍%';

UPDATE biz_notice
   SET content = REPLACE(content, '进入总行审核环节；审核通过并公示后计分生效。', '申报数据进入本轮统计。')
 WHERE content LIKE '%进入总行审核环节；审核通过并公示后计分生效%';

UPDATE biz_notice
   SET content = REPLACE(content, '计分生效。可在「战况」页查看本轮排名、累计竞标量与加投倍数。', '结果已归档，可在管理端数据统计中查看本轮竞标量与累计量。')
 WHERE content LIKE '%计分生效。可在「战况」页查看本轮排名%';