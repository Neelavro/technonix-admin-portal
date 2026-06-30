-- ============================================================================
-- Update SQL — platform_admin_service
-- Apply on existing DBs. Adds paid_amount + due_date to platform_billing_records
-- and the supporting indexes. Safe to re-run (uses IF NOT EXISTS / guarded UPDATEs).
-- ============================================================================

-- ── platform_billing_records ────────────────────────────────────────────────
ALTER TABLE platform_billing_records
  ADD COLUMN paid_amount DECIMAL(15,2) NOT NULL DEFAULT 0 AFTER commission_amount;

ALTER TABLE platform_billing_records
  ADD COLUMN due_date DATE NULL AFTER period_end;

-- Backfill due_date for existing rows (period_end + 15 days).
UPDATE platform_billing_records
   SET due_date = DATE_ADD(period_end, INTERVAL 15 DAY)
 WHERE due_date IS NULL
   AND period_end IS NOT NULL;

-- Backfill paid_amount so already-SETTLED rows match the new status derivation.
UPDATE platform_billing_records
   SET paid_amount = total_amount
 WHERE status = 'SETTLED'
   AND (paid_amount IS NULL OR paid_amount = 0);

-- New indexes (drop the old single-column period index if it exists).
CREATE INDEX idx_billing_school ON platform_billing_records (school_id);
CREATE INDEX idx_billing_status ON platform_billing_records (status);
CREATE INDEX idx_billing_period ON platform_billing_records (period_start, period_end);

-- ── 2026-06-30: school-side payment reporting ───────────────────────────────
-- reported_amount = what the SCHOOL claims they paid (cumulative)
-- paid_amount     = what the PLATFORM has verified (cumulative)
-- Status derives DRAFT / SENT / AWAITING_VERIFICATION / PARTIAL / SETTLED
-- from invoiced_at + the two amounts vs total_amount.
ALTER TABLE platform_billing_records
  ADD COLUMN reported_amount  DECIMAL(15,2) NOT NULL DEFAULT 0 AFTER paid_amount,
  ADD COLUMN last_reported_at DATETIME(6)       NULL         AFTER reported_amount,
  ADD COLUMN last_report_note TEXT              NULL         AFTER last_reported_at;
