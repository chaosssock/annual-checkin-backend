-- 本地开发种子数据

-- 注意：dev 环境签到时间窗设为 NULL（不限制），便于任意时间联调。
-- 晚会日期仍保留在 start_at/end_at；生产环境通过后台配置实际签到窗口。
INSERT INTO events (id, name, start_at, end_at, checkin_open_at, checkin_close_at,
  venue_lat, venue_lng, geo_radius_m, geo_accuracy_limit_m, dynamic_code_enabled,
  dynamic_code_period_sec, dynamic_code_secret)
VALUES (1, '2026 年度晚会', '2027-01-15 18:30:00', '2027-01-15 22:00:00',
  NULL, NULL,
  31.2304160, 121.4737010, 500, 1000, TRUE, 30, 'annual-checkin-dev-secret-change-me');

INSERT INTO departments (id, event_id, name, sort_order) VALUES
  (1, 1, '研发部', 1), (2, 1, '产品部', 2), (3, 1, '设计部', 3),
  (4, 1, '市场部', 4), (5, 1, '销售部', 5), (6, 1, '运营部', 6),
  (7, 1, '人力资源部', 7), (8, 1, '财务部', 8), (9, 1, '行政部', 9), (10, 1, '法务部', 10);

-- 少量员工用于登录与签到联调（工号 E10001~E10005）
INSERT INTO employees (id, event_id, emp_no, name, dept_id, phone_last4, is_guest) VALUES
  (1, 1, 'E10001', '张伟',   1, '1234', FALSE),
  (2, 1, 'E10002', '李芳',   2, '2345', FALSE),
  (3, 1, 'E10003', '王强',   1, '3456', FALSE),
  (4, 1, 'E10004', '刘敏',   3, '4567', FALSE),
  (5, 1, 'E10005', '陈静',  10, '5678', TRUE);

-- 管理员 admin / 工作人员 staff，密码均为 BCrypt("123456")（真实 hash，已验证 matches）
INSERT INTO admins (id, username, password_hash, role, display_name) VALUES
  (1, 'admin', '$2a$10$3WrycA/hm1xANVxiM5r97ebi3U3LuYavVgzgG3frHuO5BmizuHaEG', 'admin', '系统管理员'),
  (2, 'staff', '$2a$10$3WrycA/hm1xANVxiM5r97ebi3U3LuYavVgzgG3frHuO5BmizuHaEG', 'staff', '现场工作人员');

INSERT INTO lottery_prizes (id, event_id, name, level, quota, sort_order) VALUES
  (1, 1, '特等奖', 1, 1, 1), (2, 1, '一等奖', 2, 3, 2), (3, 1, '二等奖', 3, 8, 3);
