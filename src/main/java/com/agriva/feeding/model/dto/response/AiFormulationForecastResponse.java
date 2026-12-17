package com.agriva.feeding.model.dto.response;

import com.agriva.feeding.port.ConsumerType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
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
    private Long numberOfHead;
    private BigDecimal initialWeightKg;
    private BigDecimal targetWeightKg;
    private BigDecimal waterTemperatureC;
    private BigDecimal targetCpValue;
    private BigDecimal targetQuantityKg;
    private String formulationName;
    private LocalDate productionDate;
    private BigDecimal computedCpValue;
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
    private List<GrowthStage> growthStages;
    private TotalRequirements totalRequirements;
    private BigDecimal formulatedFeedKg;
    private UUID producedFormulationId;
    private UUID producedBatchId;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Line {
        private UUID ingredientId;
        private String ingredientName;
        private BigDecimal crudeProteinPct;
        private BigDecimal inclusionPercent;
        private BigDecimal calculatedQuantityKg;
        private String aiExplanation;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GrowthStage {
        private String stageName;
        private BigDecimal startWeight;
        private BigDecimal endWeight;
        private Integer daysInStage;
        private BigDecimal feedConsumed;
        private BigDecimal dailyFeedRequirement;
        private Integer feedingTimesPerDay;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TotalRequirements {
        private BigDecimal totalFeedRequired;
        private Integer totalDaysRequired;
        private BigDecimal averageDailyFeed;
    }
}