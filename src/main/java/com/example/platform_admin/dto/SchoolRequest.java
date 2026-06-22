package com.example.platform_admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SchoolRequest {

    @NotBlank(message = "School name is required")
    private String name;

    @NotBlank(message = "Contact email is required")
    @Email(message = "Invalid email format")
    private String contactEmail;

    private String contactPhone;
    private String address;
    private String country;
    private String timezone;

    @NotBlank(message = "Plan is required")
    private String plan;

    private String notes;

    /** URL of the school's GET /api/platform/metrics endpoint. */
    private String metricsEndpoint;
    /** Shared secret sent as X-Platform-Secret to the metrics endpoint. */
    private String metricsSecret;
}
