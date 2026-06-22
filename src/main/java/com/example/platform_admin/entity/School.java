package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "schools")
@Getter
@Setter
public class School {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String contactEmail;
    private String contactPhone;
    private String address;
    private String country;
    private String timezone;

    @Enumerated(EnumType.STRING)
    private SchoolStatus status;

    private String plan;

    private LocalDateTime onboardedAt;

    @Column(columnDefinition = "TEXT")
    private String notes;

    // ── Live metrics integration ──────────────────────────────────────────
    /** Full URL to the school's GET /api/platform/metrics endpoint. */
    @Column(name = "metrics_endpoint", length = 500)
    private String metricsEndpoint;
    /** Shared secret sent as X-Platform-Secret. Stored plain for now; move to
        the credential vault later if multi-tenant key rotation matters. */
    @Column(name = "metrics_secret", length = 255)
    private String metricsSecret;
    private LocalDateTime lastMetricFetchAt;
    @Column(length = 20)
    private String lastMetricFetchStatus; // SUCCESS / FAILED / null
    @Column(length = 1000)
    private String lastMetricFetchError;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
