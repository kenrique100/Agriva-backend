package com.agriva.feeding.model.dto.request;

import com.agriva.feeding.port.ConsumerType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class AiFormulationForecastRequest {

    @NotNull
    private ConsumerType consumerType;

    /** Pond id for FISHERY, house id for POULTRY (optional). */
    private UUID cohortId;

    @NotBlank
    @Size(max = 50)
    private String species;

    @Positive
    private Long numberOfHead;

    @DecimalMin("0.0001")
    private BigDecimal initialWeightKg;

    @NotNull
    @DecimalMin("0.0001")
    private BigDecimal targetWeightKg;

    @DecimalMin("1")
    @DecimalMax("45")
    private BigDecimal waterTemperatureC;

    @DecimalMin("0.01")
    @DecimalMax("100")
    private BigDecimal targetCpValue;

    private UUID formulaTemplateId;

    @Size(max = 30)
    private String productionType;

    @Size(max = 30)
    private String growthStage;

    @Positive
    private Integer forecastPeriodDays;

    @Size(max = 100)
    private String formulationName;

    private LocalDate productionDate;

    private BigDecimal targetQuantityKg;
}