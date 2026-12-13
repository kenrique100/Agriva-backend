package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.DemandForecastResponse;
import com.agriva.feeding.model.entity.DemandForecast;
import com.agriva.feeding.model.entity.DemandForecastStage;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class DemandForecastMapper {

    private final ObjectMapper objectMapper;

    public DemandForecastResponse toResponse(DemandForecast f, List<DemandForecastStage> stages) {
        List<DemandForecastResponse.Stage> stageDtos = stages.stream()
                .map(s -> DemandForecastResponse.Stage.builder()
                        .stageIndex(s.getStageIndex())
                        .stageName(s.getStageName())
                        .startWeightKg(s.getStartWeightKg())
                        .endWeightKg(s.getEndWeightKg())
                        .daysInStage(s.getDaysInStage())
                        .feedConsumedKg(s.getFeedConsumedKg())
                        .dailyFeedRequirementKg(s.getDailyFeedRequirementKg())
                        .feedingTimesPerDay(s.getFeedingTimesPerDay())
                        .build())
                .toList();

        return DemandForecastResponse.builder()
                .id(f.getId())
                .farmId(f.getFarmId())
                .species(f.getSpecies())
                .numberOfHead(f.getNumberOfHead())
                .initialWeightKg(f.getInitialWeightKg())
                .targetWeightKg(f.getTargetWeightKg())
                .waterTemperatureC(f.getWaterTemperatureC())
                .targetCpValue(f.getTargetCpValue())
                .formulaTemplateId(f.getFormulaTemplateId())
                .pondId(f.getPondId())
                .houseId(f.getHouseId())
                .totalFeedKg(f.getTotalFeedKg())
                .totalDays(f.getTotalDays())
                .averageDailyFeedKg(f.getAverageDailyFeedKg())
                .algorithmVersion(f.getAlgorithmVersion())
                .createdAt(f.getCreatedAt())
                .stages(stageDtos)
                .computedCpValue(f.getComputedCpValue())
                .nutrientSummary(parseSummary(f.getNutrientSummaryJson()))
                .consumerType(f.getConsumerType())
                .productionType(f.getProductionType())
                .growthStage(f.getGrowthStage())
                .forecastPeriodDays(f.getForecastPeriodDays())
                .assumptions(parseStringList(f.getAssumptionsJson()))
                .weeklyBreakdown(parseWeekly(f.getWeeklyBreakdownJson()))
                .monthlyBreakdown(parseMonthly(f.getMonthlyBreakdownJson()))
                .feedShortageFlag(f.isFeedShortageFlag())
                .estimatedAvailableKg(f.getEstimatedAvailableKg())
                .build();
    }

    private Map<String, BigDecimal> parseSummary(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Failed to parse nutrientSummaryJson: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Failed to parse assumptionsJson: {}", e.getMessage());
            return List.of();
        }
    }

    private List<DemandForecastResponse.Weekly> parseWeekly(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<Map<String, Object>> raw = objectMapper.readValue(json, new TypeReference<>() {});
            return raw.stream()
                    .map(m -> DemandForecastResponse.Weekly.builder()
                            .weekNumber(toInt(m.get("weekNumber")))
                            .feedKg(toBigDecimal(m.get("feedKg")))
                            .feedingCount(toInt(m.get("feedingCount")))
                            .build())
                    .toList();
        } catch (Exception e) {
            log.warn("Failed to parse weeklyBreakdownJson: {}", e.getMessage());
            return List.of();
        }
    }

    private List<DemandForecastResponse.Monthly> parseMonthly(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<Map<String, Object>> raw = objectMapper.readValue(json, new TypeReference<>() {});
            return raw.stream()
                    .map(m -> DemandForecastResponse.Monthly.builder()
                            .monthNumber(toInt(m.get("monthNumber")))
                            .feedKg(toBigDecimal(m.get("feedKg")))
                            .build())
                    .toList();
        } catch (Exception e) {
            log.warn("Failed to parse monthlyBreakdownJson: {}", e.getMessage());
            return List.of();
        }
    }

    private static Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(o.toString()); } catch (Exception e) { return null; }
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return null;
        if (o instanceof BigDecimal bd) return bd;
        if (o instanceof Number n) return new BigDecimal(n.toString());
        try { return new BigDecimal(o.toString()); } catch (Exception e) { return null; }
    }
}