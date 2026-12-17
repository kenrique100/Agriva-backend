package com.agriva.farming.model.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class HarvestSuggestionRequest {
    @NotBlank
    private String cropName;
    private String variety;
    @NotNull
    private LocalDate plantingDate;
    private UUID fieldId;
    private UUID cropId;
}