-- =====================================================================
--  V5：Web 版登录（账号 + 口令）
--  去掉企微小程序免登后，sys_user 增加登录账号与口令哈希；
--  wecom_userid 变成可选字段（保留列，便于将来接企业微信扫码）。
--  演示账号口令统一为 123456（PBKDF2-HMAC-SHA256，12 万次迭代）。
-- =====================================================================

ALTER TABLE sys_user
  ADD COLUMN username      VARCHAR(64)  NULL COMMENT '登录账号' AFTER id,
  ADD COLUMN password_hash VARCHAR(200) NULL COMMENT 'PBKDF2 口令哈希' AFTER username,
  MODIFY COLUMN wecom_userid VARCHAR(64) NULL COMMENT '企业微信 userid（可选）';

UPDATE sys_user SET username = wecom_userid WHERE username IS NULL;

UPDATE sys_user
SET password_hash = 'pbkdf2$120000$TSD9ogzhl6+P/mtaID+elg==$FW4DzuaBW6sygncrVTg6twK3DwVR6+L3i/4IbuoeMHU='
WHERE password_hash IS NULL;

ALTER TABLE sys_user ADD UNIQUE KEY uk_user_username (username);