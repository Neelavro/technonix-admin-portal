package com.example.platform_admin.dto;

import com.example.platform_admin.entity.Product;
import com.example.platform_admin.entity.School;
import com.example.platform_admin.entity.SchoolStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class SchoolResponse {

    private Long id;
    private String name;
    private String contactEmail;
    private String contactPhone;
    private String address;
    private String country;
    private String timezone;
    private SchoolStatus status;
    private String plan;
    private LocalDateTime onboardedAt;
    private String notes;
    private String metricsEndpoint;
    /** Whether a metrics secret is configured. The secret value itself is never returned. */
    private boolean metricsSecretSet;
    private LocalDateTime lastMetricFetchAt;
    private String lastMetricFetchStatus;
    private String lastMetricFetchError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<Product> activeProducts;

    public static SchoolResponse from(School school, List<Product> activeProducts) {
        SchoolResponse r = new SchoolResponse();
        r.id = school.getId();
        r.name = school.getName();
        r.contactEmail = school.getContactEmail();
        r.contactPhone = school.getContactPhone();
        r.address = school.getAddress();
        r.country = school.getCountry();
        r.timezone = school.getTimezone();
        r.status = school.getStatus();
        r.plan = school.getPlan();
        r.onboardedAt = school.getOnboardedAt();
        r.notes = school.getNotes();
        r.metricsEndpoint = school.getMetricsEndpoint();
        r.metricsSecretSet = school.getMetricsSecret() != null && !school.getMetricsSecret().isBlank();
        r.lastMetricFetchAt = school.getLastMetricFetchAt();
        r.lastMetricFetchStatus = school.getLastMetricFetchStatus();
        r.lastMetricFetchError = school.getLastMetricFetchError();
        r.createdAt = school.getCreatedAt();
        r.updatedAt = school.getUpdatedAt();
        r.activeProducts = activeProducts;
        return r;
    }
}
