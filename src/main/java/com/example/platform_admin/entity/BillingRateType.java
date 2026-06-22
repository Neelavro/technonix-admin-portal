package com.example.platform_admin.entity;

/**
 * How a {@link SchoolBillingRate} translates into an invoice line.
 *
 *   PER_ENROLLMENT — quantity = active enrollments at snapshot time, total = qty × amount
 *   FLAT_MONTHLY   — quantity = 1, total = amount (e.g. fixed maintenance fee)
 *   ONE_TIME       — NOT auto-included in monthly generation; admin adds manually
 *                    (e.g. setup fee, migration cost)
 */
public enum BillingRateType {
    PER_ENROLLMENT,
    FLAT_MONTHLY,
    ONE_TIME
}
