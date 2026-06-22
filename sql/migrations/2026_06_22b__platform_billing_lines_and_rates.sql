-- ============================================================================
-- Migration: Per-school billing rates + line-item invoices (Flow 4)
-- ============================================================================
-- Adds:
--   - school_billing_rates: configurable rate categories per school
--   - platform_billing_lines: line items on each invoice
-- ============================================================================

CREATE TABLE IF NOT EXISTS school_billing_rates (
  id          BIGINT          NOT NULL AUTO_INCREMENT,
  school_id   BIGINT          NOT NULL,
  code        VARCHAR(50)     NOT NULL,
  name        VARCHAR(255)    NOT NULL,
  rate_type   VARCHAR(30)     NOT NULL,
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
