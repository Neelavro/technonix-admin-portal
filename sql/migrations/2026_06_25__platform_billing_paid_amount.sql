-- ============================================================================
-- Migration: paid_amount + due_date on platform_billing_records (Flow 5)
-- ============================================================================
-- Adds:
--   - paid_amount DECIMAL: cumulative amount the school has paid against the bill
--   - due_date    DATE   : period_end + 15 days (15→15 cycle grace window)
--
-- Status is now derived from paid_amount vs total_amount:
--   paid >= total → SETTLED, 0 < paid < total → PARTIAL, paid == 0 → PENDING.
-- ============================================================================

ALTER TABLE platform_billing_records
  ADD COLUMN paid_amount DECIMAL(15,2) NOT NULL DEFAULT 0 AFTER commission_amount,
  ADD COLUMN due_date    DATE              NULL         AFTER period_end;

-- Backfill due_date for existing bills (period_end + 15 days).
UPDATE platform_billing_records
   SET due_date = DATE_ADD(period_end, INTERVAL 15 DAY)
 WHERE due_date IS NULL
   AND period_end IS NOT NULL;

-- Backfill paid_amount for already-settled records so the new status
-- derivation lines up with history.
UPDATE platform_billing_records
   SET paid_amount = total_amount
 WHERE status = 'SETTLED'
   AND (paid_amount IS NULL OR paid_amount = 0);

-- Helpful indexes for the new list / dashboard queries.
CREATE INDEX idx_billing_school   ON platform_billing_records (school_id);
CREATE INDEX idx_billing_status   ON platform_billing_records (status);
CREATE INDEX idx_billing_period   ON platform_billing_records (period_start, period_end);
