package com.agriva.feeding.model.dto.response;

import com.agriva.feeding.port.ConsumerType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AiFormulationForecastResponse {

    private UUID id;
    private UUID farmId;
    private ConsumerType consumerType;
    private UUID cohortId;
    private String species;
    private String productionType;
    private String growthStage;
    private BigDecimal targetQuantityKg;
    private String provider;
    private String model;
    private String status;
    private String validationResult;
    private String errorDetails;
    private String rejectReason;
    private Integer retryCount;
    private LocalDateTime generatedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
    private List<Line> lines;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Line {
        private UUID ingredientId;
        private BigDecimal inclusionPercent;
        private BigDecimal calculatedQuantityKg;
        private String aiExplanation;
    }
}