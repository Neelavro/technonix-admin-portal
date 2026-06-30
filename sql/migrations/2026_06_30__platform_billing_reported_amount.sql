-- ============================================================================
-- Migration: reported_amount + DRAFT/SENT flow on platform_billing_records
-- ============================================================================
-- Adds:
--   - reported_amount    DECIMAL: cumulative amount the SCHOOL says they paid
--   - last_reported_at   DATETIME: when the school last reported a payment
--   - last_report_note   TEXT    : payer note attached to the latest report
--
-- Status is now derived from invoiced_at + reported_amount + paid_amount:
--   invoiced_at IS NULL          → DRAFT
--   reported_amount > paid_amount → AWAITING_VERIFICATION
--   paid_amount >= total > 0     → SETTLED
--   paid_amount > 0 < total      → PARTIAL
--   else (sent, no payment)      → SENT
--
-- Existing rows: invoiced_at was previously set at generation time, so
-- legacy bills come in as SENT (or PARTIAL/SETTLED depending on paid_amount).
-- reported_amount defaults to 0; if you want pre-existing paid bills to
-- not show up as AWAITING_VERIFICATION, the default of 0 is correct since
-- AWAITING requires reported > paid.
-- ============================================================================

ALTER TABLE platform_billing_records
  ADD COLUMN reported_amount  DECIMAL(15,2) NOT NULL DEFAULT 0 AFTER paid_amount,
  ADD COLUMN last_reported_at DATETIME(6)       NULL         AFTER reported_amount,
  ADD COLUMN last_report_note TEXT              NULL         AFTER last_reported_at;
