package com.agriva.feeding.ai;

import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record FeedAiContext(
        UUID farmId,
        UUID userId,
        ConsumerType consumerType,
        UUID cohortId,
        String species,
        String productionType,
        String growthStage,
        long currentCount,
        BigDecimal averageWeightG,
        BigDecimal biomassKg,
        BigDecimal targetQuantityKg,
        List<AvailableIngredientLine> availableIngredients,
        List<NutrientRequirementLine> nutrientRequirements
) {
    public record AvailableIngredientLine(
            UUID ingredientId,
            String name,
            String unit,
            BigDecimal quantityOnHand,
            BigDecimal costPerUnit,
            BigDecimal crudeProteinPct
    ) {}

    public record NutrientRequirementLine(
            NutrientCode nutrientCode,
            BigDecimal minimum,
            BigDecimal target,
            BigDecimal maximum,
            String unit
    ) {}
}