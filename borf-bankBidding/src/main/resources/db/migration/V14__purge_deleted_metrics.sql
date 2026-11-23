-- 项目（指标）删除改为物理删除。
-- biz_metric 的唯一键是 (season_id, code) 且不含 deleted，逻辑删除会留下占位行，
-- 导致同编码（如 M4）再也插不进来，报「编码或名称重复」。这里清掉历史占位行。
DELETE FROM biz_metric WHERE deleted = 1;