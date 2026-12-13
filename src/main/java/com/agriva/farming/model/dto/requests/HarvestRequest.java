package com.agriva.farming.model.dto.requests;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class HarvestRequest {

    @NotNull
    private LocalDate harvestDate;

    @NotNull
    @DecimalMin(value = "0.0001", message = "Harvest quantity must be positive")
    private BigDecimal quantity;

    @Size(max = 20, message = "Unit must not exceed 20 characters")
    private String unit = "KG";

    @Size(max = 20, message = "Quality grade must not exceed 20 characters")
    private String qualityGrade;

    private UUID linkedIncomeId;
}