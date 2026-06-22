package com.example.platform_admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TicketNoteRequest {

    @NotBlank(message = "Note text is required")
    private String note;

    private Boolean isInternal = false;
}
