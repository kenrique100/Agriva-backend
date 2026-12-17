package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
public class AiForecastMapper {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public AiFormulationForecastResponse toResponse(FeedFormulationForecast f,
                                                    List<FeedFormulationForecastLine> lines) {
        List<AiFormulationForecastResponse.GrowthStage> stages = readStages(f.getGrowthStagesJson());
        AiFormulationForecastResponse.TotalRequirements total = readTotal(f.getTotalRequirementsJson());

        List<AiFormulationForecastResponse.Line> lineDtos = lines == null
                ? List.of()
                : lines.stream().map(this::toLine).toList();

        BigDecimal formulated = lineDtos.stream()
                .map(l -> l.getCalculatedQuantityKg() == null ? BigDecimal.ZERO : l.getCalculatedQuantityKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return AiFormulationForecastResponse.builder()
                .id(f.getId())
                .farmId(f.getFarmId())
                .consumerType(f.getConsumerType())
                .cohortId(f.getCohortId())
                .species(f.getSpecies())
                .productionType(f.getProductionType())
                .growthStage(f.getGrowthStage())
                .numberOfHead(f.getNumberOfHead())
                .initialWeightKg(f.getInitialWeightKg())
                .targetWeightKg(f.getTargetWeightKg())
                .waterTemperatureC(f.getWaterTemperatureC())
                .targetCpValue(f.getTargetCpValue())
                .targetQuantityKg(f.getTargetQuantityKg())
                .formulationName(f.getFormulationName())
                .productionDate(f.getProductionDate())
                .computedCpValue(f.getComputedCpValue())
                .provider(f.getProvider())
                .model(f.getModel())
                .status(f.getStatus() == null ? null : f.getStatus().name())
                .validationResult(f.getValidationResult())
                .errorDetails(f.getErrorDetails())
                .rejectReason(f.getRejectReason())
                .retryCount(f.getRetryCount())
                .generatedAt(f.getGeneratedAt())
                .approvedAt(f.getApprovedAt())
                .createdAt(f.getCreatedAt())
                .lines(lineDtos)
                .growthStages(stages)
                .totalRequirements(total)
                .formulatedFeedKg(formulated)
                .producedFormulationId(f.getProducedFormulationId())
                .producedBatchId(f.getProducedBatchId())
                .build();
    }

    private AiFormulationForecastResponse.Line toLine(FeedFormulationForecastLine l) {
        return AiFormulationForecastResponse.Line.builder()
                .ingredientId(l.getIngredientId())
                .ingredientName(l.getIngredientName())
                .crudeProteinPct(l.getCrudeProteinPct())
                .inclusionPercent(l.getInclusionPercent())
                .calculatedQuantityKg(l.getCalculatedQuantityKg())
                .aiExplanation(l.getAiExplanation())
                .build();
    }

    private List<AiFormulationForecastResponse.GrowthStage> readStages(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private AiFormulationForecastResponse.TotalRequirements readTotal(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(
                    json, AiFormulationForecastResponse.TotalRequirements.class);
        } catch (Exception e) {
            return null;
        }
    }
}