package com.example.platform_admin.dto;

import com.example.platform_admin.entity.BillingRateType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class BillingRateRequest {
    @NotBlank
    private String code;
    @NotBlank
    private String name;
    @NotNull
    private BillingRateType rateType;
    @NotNull
    @DecimalMin(value = "0", message = "amount must be >= 0")
    private BigDecimal amount;
    private String description;
    private Boolean isActive;
}
