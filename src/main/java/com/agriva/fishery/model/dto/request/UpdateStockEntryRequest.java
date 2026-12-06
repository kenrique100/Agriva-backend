package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateStockEntryRequest {

    @DecimalMin(value = "0.01", message = "Average weight must be positive")
    private BigDecimal averageWeightG;

    @Size(max = 30)
    private String stage;

    private Long expectedVersion;
}