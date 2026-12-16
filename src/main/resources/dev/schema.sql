-- H2 MySQL 兼容模式 DDL（本地开发/测试用）
-- 生产请用 sql/01-schema.sql（MySQL 版）

DROP TABLE IF EXISTS checkins;
DROP TABLE IF EXISTS lottery_winners;
DROP TABLE IF EXISTS lottery_prizes;
DROP TABLE IF EXISTS wishes;
DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS sensitive_words;
DROP TABLE IF EXISTS employees;
DROP TABLE IF EXISTS departments;
DROP TABLE IF EXISTS admins;
DROP TABLE IF EXISTS events;

CREATE TABLE events (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(128) NOT NULL,
  start_at TIMESTAMP(3) NOT NULL,
  end_at TIMESTAMP(3) NOT NULL,
  checkin_open_at TIMESTAMP(3),
  checkin_close_at TIMESTAMP(3),
  venue_lat DECIMAL(10,7),
  venue_lng DECIMAL(10,7),
  geo_radius_m INT NOT NULL DEFAULT 500,
  geo_accuracy_limit_m INT NOT NULL DEFAULT 1000,
  dynamic_code_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  dynamic_code_period_sec INT NOT NULL DEFAULT 30,
  dynamic_code_secret VARCHAR(64) NOT NULL,
  wish_auto_approve BOOLEAN NOT NULL DEFAULT FALSE,
  screen_mode VARCHAR(16) NOT NULL DEFAULT 'main',
  screen_auto_rotate_sec INT NOT NULL DEFAULT 0,
  screen_show_avatar BOOLEAN NOT NULL DEFAULT TRUE,
  guest_can_lottery BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE departments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  name VARCHAR(64) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_event_name UNIQUE (event_id, name)
);

CREATE TABLE employees (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  emp_no VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  dept_id BIGINT,
  phone_encrypted VARBINARY(255),
  phone_last4 CHAR(4),
  email VARCHAR(128),
  is_guest BOOLEAN NOT NULL DEFAULT FALSE,
  avatar_url VARCHAR(255),
  avatar_status VARCHAR(16) NOT NULL DEFAULT 'none',
  avatar_reject_reason VARCHAR(128),
  avatar_uploaded_at TIMESTAMP(3),
  avatar_reviewed_by BIGINT,
  avatar_reviewed_at TIMESTAMP(3),
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_event_emp UNIQUE (event_id, emp_no)
);
CREATE INDEX idx_event_dept ON employees(event_id, dept_id);

CREATE TABLE checkins (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  checked_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  source VARCHAR(16) NOT NULL DEFAULT 'self',
  verify_method VARCHAR(16) NOT NULL,
  geo_distance_m INT,
  geo_accuracy_m INT,
  operator_id BIGINT,
  remark VARCHAR(255),
  ip VARCHAR(45),
  user_agent VARCHAR(255),
  CONSTRAINT uk_event_employee UNIQUE (event_id, employee_id)
);
CREATE INDEX idx_event_time ON checkins(event_id, checked_at);

CREATE TABLE wishes (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  content VARCHAR(200) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'pending',
  reject_reason VARCHAR(128),
  reviewed_by BIGINT,
  reviewed_at TIMESTAMP(3),
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_wish_event_emp UNIQUE (event_id, employee_id)
);

CREATE TABLE lottery_prizes (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  name VARCHAR(64) NOT NULL,
  level INT NOT NULL,
  quota INT NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE lottery_winners (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  prize_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  drawn_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  drawn_by BIGINT,
  status VARCHAR(16) NOT NULL DEFAULT 'confirmed',
  void_reason VARCHAR(255),
  CONSTRAINT uk_lottery_event_emp UNIQUE (event_id, employee_id)
);

CREATE TABLE admins (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(64) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role VARCHAR(16) NOT NULL,
  display_name VARCHAR(64) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  last_login_at TIMESTAMP(3),
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_username UNIQUE (username)
);

CREATE TABLE audit_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  admin_id BIGINT,
  action VARCHAR(32) NOT NULL,
  target VARCHAR(128),
  detail_json VARCHAR(2000),
  ip VARCHAR(45),
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE sensitive_words (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  word VARCHAR(64) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_word UNIQUE (word)
);
