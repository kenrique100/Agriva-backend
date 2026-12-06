package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PondStatusRequest {

    @NotNull(message = "active is required")
    private Boolean active;

    @Size(max = 500)
    private String reason;
}