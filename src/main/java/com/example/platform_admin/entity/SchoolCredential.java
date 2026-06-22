package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "school_credentials")
@Getter
@Setter
public class SchoolCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long schoolId;
    private String service;
    private String username;

    @Column(columnDefinition = "LONGTEXT")
    private String encryptedPassword;

    private String lastAccessedBy;
    private LocalDateTime lastAccessedAt;
    private String accessReason;

    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
