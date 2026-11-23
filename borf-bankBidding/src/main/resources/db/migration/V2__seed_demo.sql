-- =====================================================================
-- 演示数据（demo seed）· V0.5 模型
-- 2026 赛季 · 12 家支行（A 3 / B 4 / C 5）· 三轮次（步长 1,000 / 500 / 200）
-- 说明：
--   1) 时间用 NOW() 相对值，任何时候导入都能看到「倒计时进行中」；
--   2) 分配目标 = 指标基准（12,000 / 8,000 / 6,000）× 机构规模系数，按 1,000 万取整；
--   3) 第一轮已审核 + 已公示（12 家）；第二轮已报 8 家（4 家已审、3 家待审、本行草稿）；
--      柯岩／华舍／福全／平水未参与第二轮，用于演示「未参与」与漏斗；
--   4) 本行（柯桥支行，org=2，账号 zhangxx）第二轮为草稿 1,500／1,500／1,500（恰达 A 类门槛），
--      用于演示「跑门槛 → 提示止步 → 提交 → 审核 → 公示 → 排名」完整链路；
--   5) 实绩已按分配目标的 0.85～1.30 倍预置，供「赛季计分」直接生成。
-- 生产环境请删除本脚本或改 spring.flyway.locations 只跑 V1。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------- 赛季 ----------
INSERT INTO sys_season (id, code, name, status, start_date, end_date) VALUES
  (1, '2026', '2026 年度劳动竞赛', 'RUNNING', DATE_SUB(CURDATE(), INTERVAL 45 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY));

-- ---------- 机构（12 家支行，含后台维护的 A/B/C 类别） ----------
INSERT INTO sys_org (id, org_code, name, short_name, area, org_level, org_class, class_update_time, sort) VALUES
  (1,  'B001', '轻纺城支行', '轻纺城', '柯桥区', '一级支行', 'A', DATE_SUB(NOW(), INTERVAL 46 DAY), 1),
  (2,  'B002', '柯桥支行',   '柯桥',   '柯桥区', '一级支行', 'A', DATE_SUB(NOW(), INTERVAL 46 DAY), 2),
  (3,  'B003', '滨海支行',   '滨海',   '柯桥区', '一级支行', 'A', DATE_SUB(NOW(), INTERVAL 46 DAY), 3),
  (4,  'B004', '钱清支行',   '钱清',   '柯桥区', '一级支行', 'B', DATE_SUB(NOW(), INTERVAL 46 DAY), 4),
  (5,  'B005', '杨汛桥支行', '杨汛桥', '柯桥区', '一级支行', 'B', DATE_SUB(NOW(), INTERVAL 46 DAY), 5),
  (6,  'B006', '柯岩支行',   '柯岩',   '柯桥区', '一级支行', 'B', DATE_SUB(NOW(), INTERVAL 46 DAY), 6),
  (7,  'B007', '华舍支行',   '华舍',   '柯桥区', '一级支行', 'B', DATE_SUB(NOW(), INTERVAL 46 DAY), 7),
  (8,  'B008', '齐贤支行',   '齐贤',   '柯桥区', '一级支行', 'C', DATE_SUB(NOW(), INTERVAL 46 DAY), 8),
  (9,  'B009', '安昌支行',   '安昌',   '柯桥区', '一级支行', 'C', DATE_SUB(NOW(), INTERVAL 46 DAY), 9),
  (10, 'B010', '福全支行',   '福全',   '柯桥区', '一级支行', 'C', DATE_SUB(NOW(), INTERVAL 46 DAY), 10),
  (11, 'B011', '兰亭支行',   '兰亭',   '柯桥区', '一级支行', 'C', DATE_SUB(NOW(), INTERVAL 46 DAY), 11),
  (12, 'B012', '平水支行',   '平水',   '柯桥区', '一级支行', 'C', DATE_SUB(NOW(), INTERVAL 46 DAY), 12);

-- ---------- 用户（免登按 wecom_userid 匹配；mock 模式用同一 userid 作为 code） ----------
INSERT INTO sys_user (id, wecom_userid, name, org_id, role, job_title) VALUES
  (1001, 'zhangxx',  '张行长', 2,    'BRANCH_BIDDER', '柯桥支行行长'),
  (1002, 'hqadmin',  '王主任', NULL, 'HQ_ADMIN',      '劳动竞赛办公室 主任'),
  (1003, 'hqleader', '李行长', NULL, 'HQ_LEADER',     '分管行长');

-- ---------- 指标（等权，颜色与原型一致） ----------
INSERT INTO biz_metric (id, season_id, code, name, short_name, unit, weight, color, sort) VALUES
  (21, 1, 'DEP',  '存款日均新增',             '存款', '万元', 0.3333, '#0094D7', 1),
  (22, 1, 'LOAN', '贷款日均新增',             '贷款', '万元', 0.3333, '#12A65A', 2),
  (23, 1, 'WLTH', '客户财富管理规模日均新增', '财富', '万元', 0.3333, '#036DB8', 3);

-- ---------- 档位：Q = 累计竞标量 ÷ 本类首轮门槛 ----------
INSERT INTO biz_tier (id, season_id, code, name, min_q, max_q, base_score, coef_hit, coef_base, coef_below, tag_class, sort) VALUES
  (31, 1, 'P1', '保底档', 0.0000, 1.0000, 100.00, 1.00, 0.85, 0.60, 'gray', 1),
  (32, 1, 'P2', '进阶档', 1.0000, 1.5000, 115.00, 1.00, 0.85, 0.60, 'blue', 2),
  (33, 1, 'P3', '挑战档', 1.5000, 2.0000, 135.00, 1.00, 0.85, 0.60, 'deep', 3),
  (34, 1, 'P4', '卓越档', 2.0000, NULL,   160.00, 1.00, 0.85, 0.60, 'red',  4);

-- ---------- 轮次：步长 1,000 / 500 / 200；晋级门槛 A/B/C；终轮不设 ----------
INSERT INTO biz_round (id, season_id, round_no, name, status, step_value, gate_a, gate_b, gate_c, cap_coef, gate_published, start_time, deadline_at, audit_time, public_time, sort) VALUES
  (11, 1, 1, '第一轮', 'PUBLISHED',   1000, 4000, 3000, 2000, 1.0, 1,
   DATE_SUB(NOW(), INTERVAL 45 DAY), DATE_SUB(NOW(), INTERVAL 28 DAY),
   DATE_SUB(NOW(), INTERVAL 27 DAY), DATE_SUB(NOW(), INTERVAL 26 DAY), 1),
  (12, 1, 2, '第二轮', 'RUNNING',      500, 1500, 1000,  500, 1.0, 1,
   DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_ADD(NOW(), INTERVAL 4 DAY),
   NULL, NULL, 2),
  (13, 1, 3, '第三轮', 'NOT_STARTED',  200, NULL, NULL, NULL, 1.0, 1,
   DATE_ADD(NOW(), INTERVAL 14 DAY), DATE_ADD(NOW(), INTERVAL 24 DAY),
   NULL, NULL, 3);

-- ---------- 分配目标（12 家 × 3 项 = 36 条，均已下发） ----------
INSERT INTO biz_alloc_target (id, season_id, org_id, metric_code, alloc_value, cap_coef, status, issue_time, issuer) VALUES
  (101,1,1,'DEP',15600,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (102,1,1,'LOAN',10400,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (103,1,1,'WLTH',7800,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (104,1,2,'DEP',12000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (105,1,2,'LOAN',8000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (106,1,2,'WLTH',6000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (107,1,3,'DEP',10200,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (108,1,3,'LOAN',6800,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (109,1,3,'WLTH',5100,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (110,1,4,'DEP',9000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (111,1,4,'LOAN',6000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (112,1,4,'WLTH',4500,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (113,1,5,'DEP',8400,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (114,1,5,'LOAN',5600,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (115,1,5,'WLTH',4200,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (116,1,6,'DEP',9000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (117,1,6,'LOAN',6000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (118,1,6,'WLTH',4000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (119,1,7,'DEP',7000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (120,1,7,'LOAN',5000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (121,1,7,'WLTH',4000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (122,1,8,'DEP',7000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (123,1,8,'LOAN',4000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (124,1,8,'WLTH',3000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (125,1,9,'DEP',6000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (126,1,9,'LOAN',4000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (127,1,9,'WLTH',3000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (128,1,10,'DEP',5000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (129,1,10,'LOAN',4000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (130,1,10,'WLTH',3000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (131,1,11,'DEP',5000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (132,1,11,'LOAN',3000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (133,1,11,'WLTH',2000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (134,1,12,'DEP',4000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (135,1,12,'LOAN',3000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室'),
  (136,1,12,'WLTH',2000,NULL,'ISSUED',DATE_SUB(NOW(), INTERVAL 46 DAY),'劳动竞赛办公室');

-- ---------- 第一轮申报（12 家全部申报并审核通过，本轮已公示） ----------
-- add_value = 本轮竞标量；cum_value = 截至本轮累计
INSERT INTO biz_bid (id, season_id, round_no, org_id, metric_code, alloc_snapshot, class_snapshot, gate_snapshot, add_value, cum_value, steps, status, submit_time, submit_user_name) VALUES
  (1001,1,1,1,'DEP', 15600,'A',4000,6000,6000,6,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'轻纺城支行'),
  (1002,1,1,1,'LOAN',10400,'A',4000,5000,5000,5,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'轻纺城支行'),
  (1003,1,1,1,'WLTH', 7800,'A',4000,4000,4000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'轻纺城支行'),
  (1004,1,1,2,'DEP', 12000,'A',4000,6000,6000,6,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'张行长'),
  (1005,1,1,2,'LOAN', 8000,'A',4000,5000,5000,5,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'张行长'),
  (1006,1,1,2,'WLTH', 6000,'A',4000,4000,4000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'张行长'),
  (1007,1,1,3,'DEP', 10200,'A',4000,5000,5000,5,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'滨海支行'),
  (1008,1,1,3,'LOAN', 6800,'A',4000,4000,4000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'滨海支行'),
  (1009,1,1,3,'WLTH', 5100,'A',4000,4000,4000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'滨海支行'),
  (1010,1,1,4,'DEP',  9000,'B',3000,4000,4000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'钱清支行'),
  (1011,1,1,4,'LOAN', 6000,'B',3000,4000,4000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'钱清支行'),
  (1012,1,1,4,'WLTH', 4500,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'钱清支行'),
  (1013,1,1,5,'DEP',  8400,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'杨汛桥支行'),
  (1014,1,1,5,'LOAN', 5600,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'杨汛桥支行'),
  (1015,1,1,5,'WLTH', 4200,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'杨汛桥支行'),
  (1016,1,1,6,'DEP',  9000,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'柯岩支行'),
  (1017,1,1,6,'LOAN', 6000,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'柯岩支行'),
  (1018,1,1,6,'WLTH', 4000,'B',3000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'柯岩支行'),
  (1019,1,1,7,'DEP',  7000,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'华舍支行'),
  (1020,1,1,7,'LOAN', 5000,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'华舍支行'),
  (1021,1,1,7,'WLTH', 4000,'B',3000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'华舍支行'),
  (1022,1,1,8,'DEP',  7000,'C',2000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'齐贤支行'),
  (1023,1,1,8,'LOAN', 4000,'C',2000,3000,3000,3,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'齐贤支行'),
  (1024,1,1,8,'WLTH', 3000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'齐贤支行'),
  (1025,1,1,9,'DEP',  6000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'安昌支行'),
  (1026,1,1,9,'LOAN', 4000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'安昌支行'),
  (1027,1,1,9,'WLTH', 3000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'安昌支行'),
  (1028,1,1,10,'DEP', 5000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'福全支行'),
  (1029,1,1,10,'LOAN',4000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'福全支行'),
  (1030,1,1,10,'WLTH',3000,'C',2000,1000,1000,1,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'福全支行'),
  (1031,1,1,11,'DEP', 5000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'兰亭支行'),
  (1032,1,1,11,'LOAN',3000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'兰亭支行'),
  (1033,1,1,11,'WLTH',2000,'C',2000,1000,1000,1,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'兰亭支行'),
  (1034,1,1,12,'DEP', 4000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'平水支行'),
  (1035,1,1,12,'LOAN',3000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'平水支行'),
  (1036,1,1,12,'WLTH',2000,'C',2000,2000,2000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 40 DAY),'平水支行');

-- ---------- 第二轮申报（8 家已报；4 家已审核通过 / 3 家待审核 / 本行为草稿） ----------
INSERT INTO biz_bid (id, season_id, round_no, org_id, metric_code, alloc_snapshot, class_snapshot, gate_snapshot, add_value, cum_value, steps, status, submit_time, submit_user_name) VALUES
  (2001,1,2,1,'DEP', 15600,'A',1500,2500,8500,5,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 2 DAY),'轻纺城支行'),
  (2002,1,2,1,'LOAN',10400,'A',1500,2000,7000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 2 DAY),'轻纺城支行'),
  (2003,1,2,1,'WLTH', 7800,'A',1500,2000,6000,4,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 2 DAY),'轻纺城支行'),
  (2004,1,2,2,'DEP', 12000,'A',1500,1500,7500,3,'DRAFT',NULL,'张行长'),
  (2005,1,2,2,'LOAN', 8000,'A',1500,1500,6500,3,'DRAFT',NULL,'张行长'),
  (2006,1,2,2,'WLTH', 6000,'A',1500,1500,5500,3,'DRAFT',NULL,'张行长'),
  (2007,1,2,3,'DEP', 10200,'A',1500,1000,6000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 2 DAY),'滨海支行'),
  (2008,1,2,3,'LOAN', 6800,'A',1500,1000,5000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 2 DAY),'滨海支行'),
  (2009,1,2,3,'WLTH', 5100,'A',1500,1000,5000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 2 DAY),'滨海支行'),
  (2010,1,2,4,'DEP',  9000,'B',1000,1000,5000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 1 DAY),'钱清支行'),
  (2011,1,2,4,'LOAN', 6000,'B',1000,1000,5000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 1 DAY),'钱清支行'),
  (2012,1,2,4,'WLTH', 4500,'B',1000,1000,4000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 1 DAY),'钱清支行'),
  (2013,1,2,5,'DEP',  8400,'B',1000,1000,4000,2,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 1 DAY),'杨汛桥支行'),
  (2014,1,2,5,'LOAN', 5600,'B',1000, 500,3500,1,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 1 DAY),'杨汛桥支行'),
  (2015,1,2,5,'WLTH', 4200,'B',1000, 500,3500,1,'AUDIT_PASS',DATE_SUB(NOW(), INTERVAL 1 DAY),'杨汛桥支行'),
  (2016,1,2,8,'DEP',  7000,'C', 500, 500,3500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 9 HOUR),'齐贤支行'),
  (2017,1,2,8,'LOAN', 4000,'C', 500, 500,3500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 9 HOUR),'齐贤支行'),
  (2018,1,2,8,'WLTH', 3000,'C', 500, 500,2500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 9 HOUR),'齐贤支行'),
  (2019,1,2,9,'DEP',  6000,'C', 500, 500,2500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 8 HOUR),'安昌支行'),
  (2020,1,2,9,'LOAN', 4000,'C', 500, 500,2500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 8 HOUR),'安昌支行'),
  (2021,1,2,9,'WLTH', 3000,'C', 500, 500,2500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 8 HOUR),'安昌支行'),
  (2022,1,2,11,'DEP', 5000,'C', 500, 500,2500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 7 HOUR),'兰亭支行'),
  (2023,1,2,11,'LOAN',3000,'C', 500, 500,2500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 7 HOUR),'兰亭支行'),
  (2024,1,2,11,'WLTH',2000,'C', 500, 500,1500,1,'SUBMITTED',DATE_SUB(NOW(), INTERVAL 7 HOUR),'兰亭支行');

-- ---------- 审核记录（第一轮 12 家通过；第二轮 4 家通过，其余待审） ----------
INSERT INTO biz_bid_audit (id, season_id, round_no, org_id, result, remark, auditor_id, auditor_name, audit_time) VALUES
  (3001,1,1,1,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3002,1,1,2,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3003,1,1,3,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3004,1,1,4,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3005,1,1,5,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3006,1,1,6,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3007,1,1,7,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3008,1,1,8,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3009,1,1,9,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3010,1,1,10,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3011,1,1,11,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3012,1,1,12,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 27 DAY)),
  (3021,1,2,1,'PASS','同意，加投幅度符合预期',1003,'李行长', DATE_SUB(NOW(), INTERVAL 2 DAY)),
  (3022,1,2,3,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 2 DAY)),
  (3023,1,2,4,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 1 DAY)),
  (3024,1,2,5,'PASS','同意',1003,'李行长', DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ---------- 公示（第一轮已公示，第二轮未公示） ----------
INSERT INTO biz_public (id, season_id, round_no, status, public_time, public_by) VALUES
  (4001, 1, 1, 'PUBLISHED', DATE_SUB(NOW(), INTERVAL 26 DAY), '李行长');

-- ---------- 实绩（按分配目标的 0.85～1.30 倍预置，供计分生成） ----------
INSERT INTO biz_perf_actual (id, season_id, org_id, metric_code, period_start, period_end, actual_value, fetch_time) VALUES
  (5001,1,1,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),20300,NOW()),
  (5002,1,1,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),13500,NOW()),
  (5003,1,1,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),10100,NOW()),
  (5004,1,2,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),13200,NOW()),
  (5005,1,2,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 8800,NOW()),
  (5006,1,2,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 6600,NOW()),
  (5007,1,3,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 9700,NOW()),
  (5008,1,3,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 6500,NOW()),
  (5009,1,3,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4800,NOW()),
  (5010,1,4,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 9500,NOW()),
  (5011,1,4,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 6300,NOW()),
  (5012,1,4,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4700,NOW()),
  (5013,1,5,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 8400,NOW()),
  (5014,1,5,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 5600,NOW()),
  (5015,1,5,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4200,NOW()),
  (5016,1,6,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 8100,NOW()),
  (5017,1,6,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 5400,NOW()),
  (5018,1,6,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 3600,NOW()),
  (5019,1,7,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 8100,NOW()),
  (5020,1,7,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 5800,NOW()),
  (5021,1,7,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4600,NOW()),
  (5022,1,8,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 6000,NOW()),
  (5023,1,8,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 3400,NOW()),
  (5024,1,8,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 2600,NOW()),
  (5025,1,9,'DEP', DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 7200,NOW()),
  (5026,1,9,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4800,NOW()),
  (5027,1,9,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 3600,NOW()),
  (5028,1,10,'DEP',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 5000,NOW()),
  (5029,1,10,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),4000,NOW()),
  (5030,1,10,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),3000,NOW()),
  (5031,1,11,'DEP',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4600,NOW()),
  (5032,1,11,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),2800,NOW()),
  (5033,1,11,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),1800,NOW()),
  (5034,1,12,'DEP',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(), 4300,NOW()),
  (5035,1,12,'LOAN',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),3200,NOW()),
  (5036,1,12,'WLTH',DATE_SUB(CURDATE(), INTERVAL 91 DAY),CURDATE(),2200,NOW());

-- ---------- 公告 ----------
INSERT INTO biz_notice (id, season_id, round_no, title, content, publisher, publish_time, sort) VALUES
  (6001, 1, 2, '第二轮竞标已开启',
   '第二轮竞标已正式开启，本轮步长 500 万元，申报截止时间为本页所示。晋级门槛：A 类 1,500／B 类 1,000／C 类 500 万元——三项指标分别判定，某项达门槛该项进入第三轮，未达门槛仍可提交但不进入后续轮次。',
   '劳动竞赛办公室', DATE_SUB(NOW(), INTERVAL 3 DAY), 2),
  (6002, 1, NULL, '关于三轮步长与晋级门槛的通知',
   '三轮步长依次为 1,000／500／200 万元，竞标量须为当轮步长整数倍。晋级门槛按机构类别设定，判定主体为单项指标；第三轮为终轮，不设门槛。累计加投上限为该指标分配目标的 1.0 倍。',
   '劳动竞赛办公室', DATE_SUB(NOW(), INTERVAL 6 DAY), 1);