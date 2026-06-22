package com.example.platform_admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GenerateBillingRequest {
    @NotNull
    private Long schoolId;
    @NotNull
    @Min(2020) @Max(2100)
    private Integer year;
    @NotNull
    @Min(1) @Max(12)
    private Integer month;
}
