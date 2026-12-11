package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class AdjustStockRequest {

    @NotBlank(message = "Species is required")
    @Size(max = 50)
    private String species;

    private Long deltaQuantity;

    @Min(value = 0, message = "New quantity must be >= 0")
    private Long newQuantity;

    @NotBlank(message = "Reason is required")
    @Size(min = 4, max = 500, message = "Reason must be 4-500 characters")
    private String reason;

    private Long expectedVersion;
}