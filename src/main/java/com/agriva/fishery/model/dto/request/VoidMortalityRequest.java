package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class VoidMortalityRequest {

    @NotBlank(message = "Void reason is required")
    @Size(min = 4, max = 500, message = "Void reason must be 4-500 characters")
    private String reason;
}