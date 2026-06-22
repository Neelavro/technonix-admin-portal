package com.example.platform_admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CredentialAccessRequest {

    @NotBlank(message = "Access reason is required")
    private String accessReason;
}
