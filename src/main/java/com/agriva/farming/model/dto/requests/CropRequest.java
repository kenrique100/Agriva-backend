package com.agriva.farming.model.dto.requests;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CropRequest {

    @NotBlank
    @Size(max = 100, message = "Crop name must not exceed 100 characters")
    private String name;

    @Size(max = 100, message = "Variety must not exceed 100 characters")
    private String variety;

    @Min(value = 1, message = "Expected days to harvest must be at least 1")
    @Max(value = 3650, message = "Expected days to harvest must not exceed 3650")
    private Integer expectedDaysToHarvest;
}