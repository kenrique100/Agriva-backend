package com.agriva.feeding.model.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ProduceFeedFromAiForecastRequest {

    @Size(max = 100)
    private String formulationName;

    @DecimalMin("0.0001")
    private BigDecimal producedKg;

    private LocalDate productionDate;

    @Size(max = 500)
    private String notes;
}