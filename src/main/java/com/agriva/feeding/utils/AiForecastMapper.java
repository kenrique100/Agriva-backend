package com.agriva.feeding.utils;

import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AiForecastMapper {

    public AiFormulationForecastResponse toResponse(FeedFormulationForecast f,
                                                    List<FeedFormulationForecastLine> lines) {
        return AiFormulationForecastResponse.builder()
                .id(f.getId())
                .farmId(f.getFarmId())
                .consumerType(f.getConsumerType())
                .cohortId(f.getCohortId())
                .species(f.getSpecies())
                .productionType(f.getProductionType())
                .growthStage(f.getGrowthStage())
                .targetQuantityKg(f.getTargetQuantityKg())
                .provider(f.getProvider())
                .model(f.getModel())
                .status(f.getStatus().name())
                .validationResult(f.getValidationResult())
                .errorDetails(f.getErrorDetails())
                .rejectReason(f.getRejectReason())
                .retryCount(f.getRetryCount())
                .generatedAt(f.getGeneratedAt())
                .approvedAt(f.getApprovedAt())
                .createdAt(f.getCreatedAt())
                .lines(lines.stream().map(this::toLine).toList())
                .build();
    }

    private AiFormulationForecastResponse.Line toLine(FeedFormulationForecastLine l) {
        return AiFormulationForecastResponse.Line.builder()
                .ingredientId(l.getIngredientId())
                .inclusionPercent(l.getInclusionPercent())
                .calculatedQuantityKg(l.getCalculatedQuantityKg())
                .aiExplanation(l.getAiExplanation())
                .build();
    }
}