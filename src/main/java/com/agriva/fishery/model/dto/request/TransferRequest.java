package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class TransferRequest {

    @NotNull(message = "Target pond is required")
    private UUID toPondId;

    @NotBlank(message = "Species is required")
    @Size(max = 50)
    private String species;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Long quantity;

    @DecimalMin(value = "0.01", message = "Average weight must be positive")
    private BigDecimal averageWeightG;

    @NotNull(message = "Occurred date is required")
    @PastOrPresent(message = "Occurred date cannot be in the future")
    private LocalDate occurredOn;

    @Size(max = 500)
    private String reason;
}