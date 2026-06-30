package com.example.platform_admin.dto;

import jakarta.validation.constraints.DecimalMin;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Platform-side verification of a school-reported payment.
 * If {@code amount} is null we verify the full school-reported amount
 * (i.e. paid_amount = reported_amount). Pass an explicit amount only when
 * verifying less than what the school reported (rare: partial bounce).
 */
@Getter
@Setter
public class VerifyPaymentRequest {
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;

    private String note;
}
