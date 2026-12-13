package com.agriva.feeding.calculator;

import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record OptimizationInput(
        UUID farmId,
        ConsumerType consumerType,
        String species,
        String productionType,
        String growthStage,
        BigDecimal targetQuantityKg,
        Map<NutrientCode, BigDecimal> nutrientTargetsPct,
        List<Candidate> candidates
) {
    public record Candidate(
            UUID ingredientId,
            String name,
            String unit,
            BigDecimal availableQty,
            BigDecimal costPerUnit,
            Map<NutrientCode, BigDecimal> nutrientProfile,
            BigDecimal maxInclusionPct,
            BigDecimal densityKgPerL
    ) {}
}