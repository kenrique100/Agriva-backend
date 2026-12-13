package com.agriva.poultry.model.dto.request;

import com.agriva.poultry.model.enums.PoultryGrowthStage;
import com.agriva.poultry.model.enums.PoultryProductionType;
import com.agriva.poultry.model.enums.PoultrySex;
import com.agriva.poultry.model.enums.PoultrySpecies;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PoultryBatchRequest {

    @NotNull(message = "Species is required")
    private PoultrySpecies species;

    @Size(max = 100)
    private String customSpeciesName;

    private PoultryProductionType productionType;

    private PoultrySex sex;

    private PoultryGrowthStage growthStage;

    @NotNull(message = "Initial count is required")
    @Positive(message = "Initial count must be greater than zero")
    private Long initialCount;

    @NotNull(message = "Arrival date is required")
    @PastOrPresent(message = "Arrival date cannot be in the future")
    private LocalDate arrivalDate;

    @DecimalMin(value = "0.01", message = "Average weight must be positive")
    private BigDecimal averageWeightG;
}