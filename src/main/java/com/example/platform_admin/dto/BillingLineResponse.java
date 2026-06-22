package com.example.platform_admin.dto;

import com.example.platform_admin.entity.BillingRateType;
import com.example.platform_admin.entity.PlatformBillingLine;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class BillingLineResponse {
    private Long id;
    private String categoryCode;
    private String categoryName;
    private BillingRateType rateType;
    private BigDecimal rateAmount;
    private Integer quantity;
    private BigDecimal lineTotal;
    private String description;

    public static BillingLineResponse from(PlatformBillingLine l) {
        BillingLineResponse out = new BillingLineResponse();
        out.id = l.getId();
        out.categoryCode = l.getCategoryCode();
        out.categoryName = l.getCategoryName();
        out.rateType = l.getRateType();
        out.rateAmount = l.getRateAmount();
        out.quantity = l.getQuantity();
        out.lineTotal = l.getLineTotal();
        out.description = l.getDescription();
        return out;
    }
}
