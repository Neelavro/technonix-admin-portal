-- ============================================================================
-- platform_admin schema (consolidated)
-- ============================================================================
-- Single CREATE TABLE per object. Replaces the per-phase migrations under
-- sql/migrations/. Run on a clean DB:
--
--   mysql -u root -p < schema.sql
--
-- To wipe and rebuild:
--   DROP DATABASE platform_admin;
--   mysql -u root -p < schema.sql
--
-- Hibernate is set to ddl-auto=none — all future schema changes are deliberate
-- ALTER statements.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS platform_admin
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE platform_admin;

-- ── platform_admins ────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS platform_admins (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  username        VARCHAR(255) NOT NULL,
  email           VARCHAR(255) NOT NULL,
  password_hash   VARCHAR(255)     NULL,
  role            VARCHAR(50)      NULL,
  is_active       BIT(1)           NULL,
  mfa_enabled     BIT(1)           NULL,
  mfa_secret      VARCHAR(255)     NULL,
  last_login_at   DATETIME(6)      NULL,
  last_login_ip   VARCHAR(50)      NULL,
  created_at      DATETIME(6)      NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_platform_admins_username (username),
  UNIQUE KEY uq_platform_admins_email (email)
);

-- ── schools (with metrics integration columns) ─────────────────────────────
CREATE TABLE IF NOT EXISTS schools (
  id                          BIGINT       NOT NULL AUTO_INCREMENT,
  name                        VARCHAR(255)     NULL,
  contact_email               VARCHAR(255)     NULL,
  contact_phone               VARCHAR(50)      NULL,
  address                     VARCHAR(500)     NULL,
  country                     VARCHAR(100)     NULL,
  timezone                    VARCHAR(100)     NULL,
  status                      VARCHAR(50)      NULL,
  plan                        VARCHAR(50)      NULL,
  onboarded_at                DATETIME(6)      NULL,
  notes                       TEXT             NULL,
  -- Live metrics integration:
  metrics_endpoint            VARCHAR(500)     NULL,
  metrics_secret              VARCHAR(255)     NULL,
  last_metric_fetch_at        DATETIME(6)      NULL,
  last_metric_fetch_status    VARCHAR(20)      NULL,
  last_metric_fetch_error     VARCHAR(1000)    NULL,
  created_at                  DATETIME(6)      NULL,
  updated_at                  DATETIME(6)      NULL,
  PRIMARY KEY (id),
  KEY idx_schools_status (status),
  KEY idx_schools_plan (plan)
);

-- ── school_ips ─────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS school_ips (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  school_id   BIGINT           NULL,
  ip_address  VARCHAR(50)      NULL,
  label       VARCHAR(255)     NULL,
  added_at    DATETIME(6)      NULL,
  PRIMARY KEY (id),
  KEY idx_school_ips_school_id (school_id),
  CONSTRAINT fk_school_ips_school FOREIGN KEY (school_id) REFERENCES schools(id) ON DELETE CASCADE
);

-- ── products ───────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS products (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(255)     NULL,
  code        VARCHAR(50)      NULL,
  description TEXT             NULL,
  is_active   BIT(1)           NULL,
  PRIMARY KEY (id),
  KEY idx_products_code (code)
);

-- ── school_products ────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS school_products (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  school_id       BIGINT           NULL,
  product_id      BIGINT           NULL,
  activated_at    DATETIME(6)      NULL,
  deactivated_at  DATETIME(6)      NULL,
  is_active       BIT(1)           NULL,
  PRIMARY KEY (id),
  KEY idx_school_products_school_id (school_id),
  KEY idx_school_products_product_id (product_id),
  CONSTRAINT fk_school_products_school  FOREIGN KEY (school_id)  REFERENCES schools(id)  ON DELETE CASCADE,
  CONSTRAINT fk_school_products_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
);

-- ── tickets ────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS tickets (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  school_id       BIGINT           NULL,
  school_name     VARCHAR(255)     NULL,
  title           VARCHAR(255)     NULL,
  description     TEXT             NULL,
  priority        VARCHAR(20)      NULL,
  status          VARCHAR(20)      NULL,
  assigned_to     VARCHAR(255)     NULL,
  created_by      VARCHAR(255)     NULL,
  created_at      DATETIME(6)      NULL,
  updated_at      DATETIME(6)      NULL,
  resolved_at     DATETIME(6)      NULL,
  ip_address      VARCHAR(50)      NULL,
  PRIMARY KEY (id),
  KEY idx_tickets_school_id (school_id),
  KEY idx_tickets_status (status),
  KEY idx_tickets_priority (priority),
  KEY idx_tickets_assigned_to (assigned_to),
  CONSTRAINT fk_tickets_school FOREIGN KEY (school_id) REFERENCES schools(id) ON DELETE CASCADE
);

-- ── ticket_notes ───────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS ticket_notes (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  ticket_id   BIGINT           NULL,
  note        TEXT             NULL,
  is_internal BIT(1)           NULL,
  created_by  VARCHAR(255)     NULL,
  created_at  DATETIME(6)      NULL,
  PRIMARY KEY (id),
  KEY idx_ticket_notes_ticket_id (ticket_id),
  CONSTRAINT fk_ticket_notes_ticket FOREIGN KEY (ticket_id) REFERENCES tickets(id) ON DELETE CASCADE
);

-- ── platform_audit_logs ────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS platform_audit_logs (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  admin_id        BIGINT           NULL,
  admin_username  VARCHAR(255)     NULL,
  action          VARCHAR(255)     NULL,
  resource        VARCHAR(255)     NULL,
  resource_id     VARCHAR(255)     NULL,
  ip_address      VARCHAR(50)      NULL,
  details         TEXT             NULL,
  timestamp       DATETIME(6)      NULL,
  PRIMARY KEY (id),
  KEY idx_audit_admin_id (admin_id),
  KEY idx_audit_timestamp (timestamp),
  KEY idx_audit_resource (resource)
);

-- ── school_metric_snapshots (one row per metric pull) ──────────────────────
CREATE TABLE IF NOT EXISTS school_metric_snapshots (
  id                            BIGINT          NOT NULL AUTO_INCREMENT,
  school_id                     BIGINT          NOT NULL,
  snapshot_at                   DATETIME(6)         NULL,
  snapshot_date                 DATE                NULL,
  -- Enrollment
  active_enrollments            BIGINT              NULL,
  inactive_enrollments          BIGINT              NULL,
  -- Activity (this month at snapshot time)
  marks_entered_month           BIGINT              NULL,
  invoices_generated_month      BIGINT              NULL,
  payments_processed_month      BIGINT              NULL,
  attendance_records_month      BIGINT              NULL,
  last_payment_at               DATETIME(6)         NULL,
  last_invoice_at               DATETIME(6)         NULL,
  -- Infrastructure
  uptime_seconds                BIGINT              NULL,
  jvm_heap_used_mb              BIGINT              NULL,
  jvm_heap_max_mb               BIGINT              NULL,
  system_ram_used_mb            BIGINT              NULL,
  system_ram_total_mb           BIGINT              NULL,
  db_size_mb                    BIGINT              NULL,
  table_count                   BIGINT              NULL,
  -- Traffic
  requests_last_24h             BIGINT              NULL,
  peak_requests_per_minute      BIGINT              NULL,
  peak_hour                     VARCHAR(8)          NULL,
  error_rate_4xx                DECIMAL(8,4)        NULL,
  error_rate_5xx                DECIMAL(8,4)        NULL,
  avg_response_time_ms          DECIMAL(10,2)       NULL,
  -- Raw + status
  metrics_json                  LONGTEXT            NULL,
  fetch_status                  VARCHAR(20)         NULL,    -- SUCCESS | FAILED
  fetch_error                   VARCHAR(1000)       NULL,
  created_at                    DATETIME(6)     NOT NULL,
  PRIMARY KEY (id),
  KEY idx_metric_school_snapshot_at (school_id, snapshot_at),
  KEY idx_metric_school_snapshot_date (school_id, snapshot_date),
  KEY idx_metric_fetch_status (fetch_status),
  CONSTRAINT fk_metric_school FOREIGN KEY (school_id) REFERENCES schools(id) ON DELETE CASCADE
);

-- ── school_billing_rates (per-school rate config) ──────────────────────────
CREATE TABLE IF NOT EXISTS school_billing_rates (
  id          BIGINT          NOT NULL AUTO_INCREMENT,
  school_id   BIGINT          NOT NULL,
  code        VARCHAR(50)     NOT NULL,
  name        VARCHAR(255)    NOT NULL,
  rate_type   VARCHAR(30)     NOT NULL,    -- PER_ENROLLMENT | FLAT_MONTHLY | ONE_TIME
  amount      DECIMAL(15,2)   NOT NULL,
  description TEXT                NULL,
  is_active   BIT(1)          NOT NULL DEFAULT b'1',
  created_at  DATETIME(6)     NOT NULL,
  updated_at  DATETIME(6)     NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_billing_rate_school_code (school_id, code),
  KEY idx_billing_rate_school (school_id),
  KEY idx_billing_rate_active (is_active),
  CONSTRAINT fk_billing_rate_school
      FOREIGN KEY (school_id) REFERENCES schools(id) ON DELETE CASCADE
);

-- ── platform_billing_records (invoice headers) ─────────────────────────────
-- Status is derived from invoiced_at + reported_amount + paid_amount:
--   invoiced_at IS NULL           → DRAFT
--   reported_amount > paid_amount → AWAITING_VERIFICATION
--   paid_amount >= total > 0      → SETTLED
--   paid_amount > 0 < total       → PARTIAL
--   else (sent, no payment)       → SENT
--
-- reported_amount = what the SCHOOL claims they paid (cumulative)
-- paid_amount     = what the PLATFORM has verified (cumulative)
CREATE TABLE IF NOT EXISTS platform_billing_records (
  id                  BIGINT          NOT NULL AUTO_INCREMENT,
  school_id           BIGINT              NULL,
  school_name         VARCHAR(255)        NULL,
  period_start        DATE                NULL,
  period_end          DATE                NULL,
  due_date            DATE                NULL,    -- period_end + 15 days
  total_transactions  INT                 NULL,
  total_amount        DECIMAL(15,2)       NULL,
  commission_rate     DECIMAL(8,4)        NULL,
  commission_amount   DECIMAL(15,2)       NULL,
  paid_amount         DECIMAL(15,2)   NOT NULL DEFAULT 0,
  reported_amount     DECIMAL(15,2)   NOT NULL DEFAULT 0,
  last_reported_at    DATETIME(6)         NULL,
  last_report_note    TEXT                NULL,
  status              VARCHAR(30)         NULL,    -- DRAFT | SENT | AWAITING_VERIFICATION | PARTIAL | SETTLED
  invoiced_at         DATETIME(6)         NULL,    -- set when admin sends the bill to the school
  settled_at          DATETIME(6)         NULL,
  notes               TEXT                NULL,
  PRIMARY KEY (id),
  KEY idx_billing_school (school_id),
  KEY idx_billing_status (status),
  KEY idx_billing_period (period_start, period_end),
  CONSTRAINT fk_billing_school FOREIGN KEY (school_id) REFERENCES schools(id) ON DELETE CASCADE
);

-- ── platform_billing_lines (invoice line items) ────────────────────────────
CREATE TABLE IF NOT EXISTS platform_billing_lines (
  id                  BIGINT          NOT NULL AUTO_INCREMENT,
  billing_record_id   BIGINT          NOT NULL,
  category_code       VARCHAR(50)     NOT NULL,
  category_name       VARCHAR(255)    NOT NULL,
  rate_type           VARCHAR(30)     NOT NULL,
  rate_amount         DECIMAL(15,2)   NOT NULL,
  quantity            INT             NOT NULL,
  line_total          DECIMAL(15,2)   NOT NULL,
  description         TEXT                NULL,
  PRIMARY KEY (id),
  KEY idx_billing_line_record (billing_record_id),
  CONSTRAINT fk_billing_line_record
      FOREIGN KEY (billing_record_id) REFERENCES platform_billing_records(id) ON DELETE CASCADE
);

-- ============================================================================
-- Seed data
-- ============================================================================

-- First super admin (password: 123456 — change after first login)
INSERT IGNORE INTO platform_admins
  (username, email, password_hash, role, is_active, mfa_enabled, created_at)
VALUES
  ('technonix',
   'technonix.xyz@gmail.com',
   '$2a$10$arjpNuUULNb.k67G3KvnluDPoCipHE8q0fPjAfluvIp08PeD/dnom',
   'SUPER_ADMIN',
   b'1',
   b'0',
   NOW());

-- Default product (SMS)
INSERT IGNORE INTO products (name, code, description, is_active)
VALUES ('School Management System', 'SMS',
        'Core academic operations product', b'1');
