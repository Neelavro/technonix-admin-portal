package com.example.platform_admin.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "school_products")
@Getter
@Setter
public class SchoolProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long schoolId;
    private Long productId;
    private LocalDateTime activatedAt;
    private LocalDateTime deactivatedAt;
    private Boolean isActive;
}
