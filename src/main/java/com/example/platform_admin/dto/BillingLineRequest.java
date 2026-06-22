package com.example.platform_admin.dto;

import com.example.platform_admin.entity.BillingRateType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class BillingLineRequest {
    private Long id; // null for new lines
    @NotBlank
    private String categoryCode;
    @NotBlank
    private String categoryName;
    @NotNull
    private BillingRateType rateType;
    @NotNull
    @DecimalMin(value = "0")
    private BigDecimal rateAmount;
    @NotNull
    @Min(value = 1, message = "quantity must be >= 1")
    private Integer quantity;
    private String description;
}
