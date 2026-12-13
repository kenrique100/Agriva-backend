package com.agriva.feeding.calculator;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FeedOptimizerAdapter {

    public FormulationResult toFormulationResult(OptimizationResult opt) {
        if (!opt.feasible()) {
            throw new com.agriva.shared.exception.BusinessException(
                    "Optimizer infeasible: " + opt.infeasibilityReason());
        }

        List<FormulationLineResult> lines = opt.lines().stream()
                .map(l -> new FormulationLineResult(
                        l.ingredientId(),
                        l.quantityKg(),
                        l.percentage(),
                        l.unitCost()))
                .toList();

        Map<String, BigDecimal> summary = new LinkedHashMap<>();
        opt.actualNutrientsPct().forEach((k, v) -> summary.put(k.name(), v));

        return new FormulationResult(
                lines,
                opt.totalKg(),
                opt.totalCost(),
                summary,
                "agriva-multi-nutrient-optimizer-v1");
    }
}