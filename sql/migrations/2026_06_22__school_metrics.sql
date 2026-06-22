-- ============================================================================
-- Migration: School metrics integration
-- ============================================================================
-- Adds:
--   - schools columns to store the metrics endpoint URL + shared secret
--   - extends school_metric_snapshots with the new metric fields
-- Run on the platform_admin database, after the initial schema.sql.
-- ============================================================================

ALTER TABLE schools
  ADD COLUMN metrics_endpoint           VARCHAR(500)     NULL,
  ADD COLUMN metrics_secret             VARCHAR(255)     NULL,
  ADD COLUMN last_metric_fetch_at       DATETIME(6)      NULL,
  ADD COLUMN last_metric_fetch_status   VARCHAR(20)      NULL,
  ADD COLUMN last_metric_fetch_error    VARCHAR(1000)    NULL;

-- ── school_metric_snapshots additions ───────────────────────────────────────
ALTER TABLE school_metric_snapshots
  ADD COLUMN snapshot_at                  DATETIME(6)      NULL,
  ADD COLUMN active_enrollments           BIGINT           NULL,
  ADD COLUMN inactive_enrollments         BIGINT           NULL,
  ADD COLUMN marks_entered_month          BIGINT           NULL,
  ADD COLUMN invoices_generated_month     BIGINT           NULL,
  ADD COLUMN payments_processed_month     BIGINT           NULL,
  ADD COLUMN attendance_records_month     BIGINT           NULL,
  ADD COLUMN last_payment_at              DATETIME(6)      NULL,
  ADD COLUMN last_invoice_at              DATETIME(6)      NULL,
  ADD COLUMN uptime_seconds               BIGINT           NULL,
  ADD COLUMN jvm_heap_used_mb             BIGINT           NULL,
  ADD COLUMN jvm_heap_max_mb              BIGINT           NULL,
  ADD COLUMN system_ram_used_mb           BIGINT           NULL,
  ADD COLUMN system_ram_total_mb          BIGINT           NULL,
  ADD COLUMN db_size_mb                   BIGINT           NULL,
  ADD COLUMN table_count                  BIGINT           NULL,
  ADD COLUMN requests_last_24h            BIGINT           NULL,
  ADD COLUMN peak_requests_per_minute     BIGINT           NULL,
  ADD COLUMN peak_hour                    VARCHAR(8)       NULL,
  ADD COLUMN error_rate_4xx               DECIMAL(8,4)     NULL,
  ADD COLUMN error_rate_5xx               DECIMAL(8,4)     NULL,
  ADD COLUMN avg_response_time_ms         DECIMAL(10,2)    NULL,
  ADD COLUMN metrics_json                 LONGTEXT         NULL,
  ADD COLUMN fetch_status                 VARCHAR(20)      NULL,
  ADD COLUMN fetch_error                  VARCHAR(1000)    NULL;

-- Backfill snapshot_at from existing snapshot_date so historical rows have a value.
UPDATE school_metric_snapshots
   SET snapshot_at = COALESCE(snapshot_at, CAST(snapshot_date AS DATETIME))
 WHERE snapshot_at IS NULL;

-- New indexes for the queries our app uses.
CREATE INDEX idx_metric_school_snapshot_at
    ON school_metric_snapshots (school_id, snapshot_at);
CREATE INDEX idx_metric_fetch_status
    ON school_metric_snapshots (fetch_status);
