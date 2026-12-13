package com.agriva.feeding.calculator;

import com.agriva.feeding.model.enums.NutrientCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record OptimizationResult(
        boolean feasible,
        String infeasibilityReason,
        List<OptimizedLine> lines,
        BigDecimal totalKg,
        BigDecimal totalCost,
        Map<NutrientCode, BigDecimal> actualNutrientsPct,
        List<String> warnings
) {
    public record OptimizedLine(
            UUID ingredientId,
            BigDecimal quantityKg,
            BigDecimal percentage,
            BigDecimal unitCost
    ) {}

    public static OptimizationResult failure(String reason) {
        return new OptimizationResult(false, reason, List.of(),
                BigDecimal.ZERO, BigDecimal.ZERO, Map.of(), List.of());
    }
}