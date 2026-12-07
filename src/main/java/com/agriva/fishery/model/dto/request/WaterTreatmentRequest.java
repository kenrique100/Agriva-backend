package com.agriva.fishery.model.dto.request;

import com.agriva.fishery.model.enums.WaterTreatmentType;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class WaterTreatmentRequest {
    @NotNull private WaterTreatmentType treatmentType;
    private String productName;
    private BigDecimal dose;
    private String doseUnit;
    private String purpose;
    @NotNull private LocalDateTime appliedAt;
    private Integer withdrawalDays;
    private CostRequest cost;
}