-- =====================================================================
-- V3：赛季参与行社
-- 说明：总行管理员可为每个赛季勾选参与竞标的机构；未参与的机构
--       不出现在全行榜单、不计入全行申报统计。
-- =====================================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS sys_season_org (
  id          BIGINT NOT NULL,
  season_id   BIGINT NOT NULL,
  org_id      BIGINT NOT NULL,
  sort        INT    NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_season_org (season_id, org_id),
  KEY idx_season_org_season (season_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='赛季参与行社';

-- 演示数据：2026 赛季 12 家支行全部参与
INSERT INTO sys_season_org (id, season_id, org_id, sort)
SELECT 5000 + o.id, 1, o.id, o.sort FROM sys_org o WHERE o.deleted = 0;