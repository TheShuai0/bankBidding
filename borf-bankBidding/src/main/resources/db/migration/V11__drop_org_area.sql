-- 去除支行的「区域」信息（页面不再展示，数据库字段同步删除）
ALTER TABLE sys_org DROP COLUMN area;