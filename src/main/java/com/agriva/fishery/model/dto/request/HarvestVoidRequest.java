package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HarvestVoidRequest {
    @NotBlank
    @Size(min = 4, max = 500)
    private String reason;
}