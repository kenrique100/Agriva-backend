package com.agriva.farming.model.dto.requests;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DaysToHarvestSuggestionRequest {
    @NotBlank
    private String cropName;
    private String variety;
    private java.util.UUID cropId;
}