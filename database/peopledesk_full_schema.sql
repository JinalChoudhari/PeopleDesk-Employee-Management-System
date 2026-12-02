-- =====================================================================
-- PeopleDesk - COMPLETE DATABASE SCRIPT (MySQL 8+)  = migrations V1 + V2
--
-- You do NOT need this file to run the app: the application creates the
-- same schema automatically on first start (Flyway). Use this file only
-- if you prefer to create the database by hand, e.g. in MySQL Workbench.
--
-- If you import it manually, start the app ONCE with these two extra
-- environment variables so Flyway knows the schema already exists:
--     SPRING_FLYWAY_BASELINE_ON_MIGRATE=true
--     SPRING_FLYWAY_BASELINE_VERSION=2
-- (After the first successful start you can remove them.)
--
-- The first Admin login is NOT in this script: the app creates it from the
-- PEOPLEDESK_ADMIN_USER / _EMAIL / _PASSWORD environment variables, with a
-- BCrypt-hashed password, so no password is ever stored in a file.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS peopledesk CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE peopledesk;

CREATE TABLE departments (
  id     BIGINT AUTO_INCREMENT PRIMARY KEY,
  name   VARCHAR(100) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT uq_departments_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE employees (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  employee_code VARCHAR(20)  NOT NULL,
  full_name     VARCHAR(120) NOT NULL,
  email         VARCHAR(150) NOT NULL,
  mobile        VARCHAR(20)  NULL,
  address       VARCHAR(300) NULL,
  photo_path    VARCHAR(255) NULL,
  department_id BIGINT       NOT NULL,
  designation   VARCHAR(100) NULL,
  joining_date  DATE         NULL,
  manager_id    BIGINT       NULL,
  status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_employees_code  UNIQUE (employee_code),
  CONSTRAINT uq_employees_email UNIQUE (email),
  CONSTRAINT fk_employees_department FOREIGN KEY (department_id) REFERENCES departments(id),
  CONSTRAINT fk_employees_manager    FOREIGN KEY (manager_id)    REFERENCES employees(id),
  INDEX idx_employees_status (status),
  INDEX idx_employees_name (full_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE users (
  id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
  username             VARCHAR(60)  NOT NULL,
  email                VARCHAR(150) NOT NULL,
  password_hash        VARCHAR(100) NOT NULL,
  role                 VARCHAR(20)  NOT NULL,
  enabled              BOOLEAN      NOT NULL DEFAULT TRUE,
  must_change_password BOOLEAN      NOT NULL DEFAULT TRUE,
  failed_attempts      INT          NOT NULL DEFAULT 0,
  locked_until         DATETIME     NULL,
  employee_id          BIGINT       NULL,
  created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_users_username UNIQUE (username),
  CONSTRAINT uq_users_email    UNIQUE (email),
  CONSTRAINT uq_users_employee UNIQUE (employee_id),
  CONSTRAINT fk_users_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Admin-only salary configuration (kept apart from the employee profile so HR never sees it)
CREATE TABLE salary_configs (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  employee_id  BIGINT        NOT NULL,
  gross_salary DECIMAL(12,2) NOT NULL,
  updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_salary_employee UNIQUE (employee_id),
  CONSTRAINT fk_salary_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE attendance (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  employee_id       BIGINT      NOT NULL,
  work_date         DATE        NOT NULL,
  check_in          DATETIME    NULL,
  check_out         DATETIME    NULL,
  status            VARCHAR(20) NOT NULL,
  late              BOOLEAN     NOT NULL DEFAULT FALSE,
  early_leave       BOOLEAN     NOT NULL DEFAULT FALSE,
  correction_reason VARCHAR(300) NULL,
  corrected_by      VARCHAR(60)  NULL,
  corrected_at      DATETIME     NULL,
  CONSTRAINT uq_attendance_emp_date UNIQUE (employee_id, work_date),
  CONSTRAINT fk_attendance_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
  INDEX idx_attendance_date (work_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE leave_policies (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  leave_type  VARCHAR(20) NOT NULL,
  annual_days INT         NOT NULL,
  CONSTRAINT uq_leave_policy_type UNIQUE (leave_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE leave_requests (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  employee_id      BIGINT       NOT NULL,
  leave_type       VARCHAR(20)  NOT NULL,
  start_date       DATE         NOT NULL,
  end_date         DATE         NOT NULL,
  days             INT          NOT NULL,
  reason           VARCHAR(500) NOT NULL,
  status           VARCHAR(20)  NOT NULL,
  decided_by       VARCHAR(60)  NULL,
  decision_comment VARCHAR(300) NULL,
  decided_at       DATETIME     NULL,
  created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_leave_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
  INDEX idx_leave_status (status),
  INDEX idx_leave_employee_dates (employee_id, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tasks (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  title       VARCHAR(150)  NOT NULL,
  description VARCHAR(1000) NULL,
  assigned_to BIGINT        NOT NULL,
  assigned_by BIGINT        NOT NULL,
  start_date  DATE          NOT NULL,
  due_date    DATE          NOT NULL,
  priority    VARCHAR(20)   NOT NULL,
  status      VARCHAR(20)   NOT NULL,
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at DATETIME     NULL,
  CONSTRAINT fk_tasks_assignee FOREIGN KEY (assigned_to) REFERENCES employees(id),
  CONSTRAINT fk_tasks_assigner FOREIGN KEY (assigned_by) REFERENCES users(id),
  INDEX idx_tasks_assignee (assigned_to),
  INDEX idx_tasks_due (due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE task_updates (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_id    BIGINT       NOT NULL,
  updated_by BIGINT       NOT NULL,
  old_status VARCHAR(20)  NULL,
  new_status VARCHAR(20)  NULL,
  comment    VARCHAR(500) NULL,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_task_updates_task FOREIGN KEY (task_id)    REFERENCES tasks(id),
  CONSTRAINT fk_task_updates_user FOREIGN KEY (updated_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE payroll (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  employee_id     BIGINT        NOT NULL,
  pay_month       DATE          NOT NULL,           -- always the 1st day of the month
  gross_salary    DECIMAL(12,2) NOT NULL,
  deductions      DECIMAL(12,2) NOT NULL DEFAULT 0,
  net_pay         DECIMAL(12,2) NOT NULL,           -- gross_salary - deductions
  deduction_notes VARCHAR(300)  NULL,
  generated_by    VARCHAR(60)   NOT NULL,
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_payroll_emp_month UNIQUE (employee_id, pay_month),
  CONSTRAINT fk_payroll_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notifications (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT       NOT NULL,
  title      VARCHAR(150) NOT NULL,
  message    VARCHAR(500) NOT NULL,
  link       VARCHAR(200) NULL,
  is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
  dedupe_key VARCHAR(120) NULL,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_notification_dedupe UNIQUE (user_id, dedupe_key),
  CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX idx_notifications_user_read (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notification_logs (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  channel           VARCHAR(10)  NOT NULL,   -- SMS or EMAIL
  recipient         VARCHAR(150) NOT NULL,
  event_type        VARCHAR(50)  NOT NULL,
  status            VARCHAR(20)  NOT NULL,   -- QUEUED / SUBMITTED / FAILED / MOCK
  provider_response VARCHAR(500) NULL,
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_notification_logs_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Used by the optional 2-step login (planned for phase 3)
CREATE TABLE otp_verifications (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT      NOT NULL,
  purpose      VARCHAR(30) NOT NULL,
  code_hash    VARCHAR(100) NOT NULL,
  expires_at   DATETIME    NOT NULL,
  attempts     INT         NOT NULL DEFAULT 0,
  used         BOOLEAN     NOT NULL DEFAULT FALSE,
  last_sent_at DATETIME    NOT NULL,
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_otp_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Set-password / reset-password links (only a SHA-256 hash of the token is stored)
CREATE TABLE password_tokens (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT       NOT NULL,
  token_hash VARCHAR(64)  NOT NULL,
  purpose    VARCHAR(20)  NOT NULL,
  expires_at DATETIME     NOT NULL,
  used       BOOLEAN      NOT NULL DEFAULT FALSE,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_password_token_hash UNIQUE (token_hash),
  CONSTRAINT fk_password_tokens_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE announcements (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  title         VARCHAR(150)  NOT NULL,
  message       VARCHAR(2000) NOT NULL,
  department_id BIGINT        NULL,              -- NULL = company-wide
  created_by    BIGINT        NOT NULL,
  send_sms      BOOLEAN       NOT NULL DEFAULT FALSE,
  created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_announcements_department FOREIGN KEY (department_id) REFERENCES departments(id),
  CONSTRAINT fk_announcements_user       FOREIGN KEY (created_by)    REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE activity_logs (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  actor_username VARCHAR(60)  NOT NULL,
  action         VARCHAR(50)  NOT NULL,
  entity_type    VARCHAR(50)  NULL,
  entity_id      BIGINT       NULL,
  details        VARCHAR(500) NULL,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_activity_created (created_at),
  INDEX idx_activity_action (action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE app_settings (
  setting_key   VARCHAR(60)  NOT NULL PRIMARY KEY,
  setting_value VARCHAR(300) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE holidays (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  holiday_date DATE         NOT NULL,
  name         VARCHAR(100) NOT NULL,
  CONSTRAINT uq_holiday_date UNIQUE (holiday_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Starting configuration (editable in the app; not sample business data)
-- ---------------------------------------------------------------------
INSERT INTO departments (name) VALUES ('HR'), ('IT'), ('Finance'), ('Sales'), ('Operations');

-- Default annual entitlements. Change them under Settings > Leave entitlements.
INSERT INTO leave_policies (leave_type, annual_days) VALUES
  ('CASUAL', 12), ('SICK', 10), ('EARNED', 15), ('UNPAID', 0);

-- schedule_configured stays 'false' until an Admin saves the work schedule,
-- so no late / early flags are calculated before that.
INSERT INTO app_settings (setting_key, setting_value) VALUES
  ('company_name', 'PeopleDesk'),
  ('schedule_configured', 'false'),
  ('work_start', '09:30'),
  ('work_end', '18:00'),
  ('grace_minutes', '10'),
  ('working_days', 'MON,TUE,WED,THU,FRI'),
  ('reminder_days_before', '1'),
  ('sms_leave', 'true'),
  ('sms_task', 'true'),
  ('sms_account', 'true');

CREATE TABLE contact_verifications (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  requested_by BIGINT       NOT NULL,
  channel      VARCHAR(10)  NOT NULL,      -- EMAIL or SMS
  target       VARCHAR(150) NOT NULL,      -- the email address or mobile number being verified
  code_hash    VARCHAR(100) NOT NULL,      -- BCrypt hash; the code itself is never stored
  expires_at   DATETIME     NOT NULL,
  attempts     INT          NOT NULL DEFAULT 0,
  verified     BOOLEAN      NOT NULL DEFAULT FALSE,
  verified_at  DATETIME     NULL,
  consumed     BOOLEAN      NOT NULL DEFAULT FALSE,
  last_sent_at DATETIME     NOT NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_contact_ver_user FOREIGN KEY (requested_by) REFERENCES users(id),
  INDEX idx_contact_ver_lookup (requested_by, channel, target),
  INDEX idx_contact_ver_target (channel, target, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
