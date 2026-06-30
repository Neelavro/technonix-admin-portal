package com.example.platform_admin.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Payload the school submits to say "we've paid this much" against one of
 * their bills. The platform admin then verifies the actual receipt before
 * the bill's verified paid_amount moves.
 */
@Getter
@Setter
public class ReportPaymentRequest {
    @NotNull
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;

    /** Optional reference / note (bKash TXN, bank slip number, etc.). */
    private String note;
}
