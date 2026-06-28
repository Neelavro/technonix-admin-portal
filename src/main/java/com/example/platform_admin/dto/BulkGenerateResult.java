package com.example.platform_admin.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class BulkGenerateResult {
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private int created;
    private int skipped;
    private int failed;
    private List<String> errors;
}
