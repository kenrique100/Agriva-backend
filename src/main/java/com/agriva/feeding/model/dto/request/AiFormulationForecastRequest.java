package com.agriva.feeding.model.dto.request;

import com.agriva.feeding.port.ConsumerType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class AiFormulationForecastRequest {

    @NotNull
    private ConsumerType consumerType;

    private UUID cohortId;

    @NotBlank
    @Size(max = 50)
    private String species;

    @Size(max = 30)
    private String productionType;

    @Size(max = 30)
    private String growthStage;

    @NotNull
    @DecimalMin(value = "0.0001")
    private BigDecimal targetQuantityKg;
}