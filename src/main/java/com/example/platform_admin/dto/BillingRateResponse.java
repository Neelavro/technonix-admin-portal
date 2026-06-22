package com.example.platform_admin.dto;

import com.example.platform_admin.entity.BillingRateType;
import com.example.platform_admin.entity.SchoolBillingRate;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class BillingRateResponse {
    private Long id;
    private Long schoolId;
    private String code;
    private String name;
    private BillingRateType rateType;
    private BigDecimal amount;
    private String description;
    private Boolean isActive;
    private LocalDateTime updatedAt;

    public static BillingRateResponse from(SchoolBillingRate r) {
        BillingRateResponse out = new BillingRateResponse();
        out.id = r.getId();
        out.schoolId = r.getSchoolId();
        out.code = r.getCode();
        out.name = r.getName();
        out.rateType = r.getRateType();
        out.amount = r.getAmount();
        out.description = r.getDescription();
        out.isActive = r.getIsActive();
        out.updatedAt = r.getUpdatedAt();
        return out;
    }
}
