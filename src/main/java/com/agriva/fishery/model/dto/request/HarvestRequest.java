package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class HarvestRequest {

    @NotBlank(message = "Species is required")
    @Size(max = 50)
    private String species;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Long quantity;

    @DecimalMin(value = "0.001", message = "Total weight must be positive")
    private BigDecimal totalWeightKg;

    @NotNull(message = "Harvest date is required")
    @PastOrPresent(message = "Harvest date cannot be in the future")
    private LocalDate harvestedAt;

    @Size(max = 100)
    private String buyer;

    @Size(max = 500)
    private String notes;

    private UUID linkedIncomeId;

    /** Stage C will enforce the withdrawal guard; harmless today. */
    private boolean overrideWithdrawal = false;

    @Size(max = 500)
    private String overrideReason;
}