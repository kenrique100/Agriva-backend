package com.agriva.fishery.model.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PondStockRequest {
    @NotBlank(message = "Species is required")
    @Size(max = 50)
    private String species;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Long quantity;

    @DecimalMin(value = "0.01", message = "Average weight must be positive")
    private BigDecimal averageWeightG;

    @Size(max = 30)
    private String stage;

    private LocalDate stockedAt;

    @Valid
    private CostRequest cost;
}