package com.agriva.feeding;

import com.agriva.feeding.calculator.FeedFormulationOptimizer;
import com.agriva.feeding.calculator.OptimizationInput;
import com.agriva.feeding.calculator.OptimizationResult;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FeedFormulationOptimizerTest {

    private final FeedFormulationOptimizer optimizer = new FeedFormulationOptimizer();

    private OptimizationInput.Candidate candidate(String name,
                                                  String available,
                                                  String cost,
                                                  String cpPercent) {
        return new OptimizationInput.Candidate(
                UUID.randomUUID(), name, "KG", new BigDecimal(available),
                new BigDecimal(cost),
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal(cpPercent)),
                new BigDecimal("100"), null);
    }

    @Test
    void nullTargetQuantityFails() {
        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", null,
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("20")),
                List.of(candidate("Soya", "100", "1", "44")));

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
        assertThat(r.infeasibilityReason()).contains("targetQuantityKg");
    }

    @Test
    void zeroTargetQuantityFails() {
        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", BigDecimal.ZERO,
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("20")),
                List.of(candidate("Soya", "100", "1", "44")));

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
    }

    @Test
    void noCandidatesFails() {
        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", new BigDecimal("100"),
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("20")),
                List.of());

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
        assertThat(r.infeasibilityReason()).contains("No ingredients");
    }

    @Test
    void allZeroStockCandidatesFails() {
        OptimizationInput.Candidate zeroStock = new OptimizationInput.Candidate(
                UUID.randomUUID(), "Soya", "KG", BigDecimal.ZERO,
                new BigDecimal("1"),
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("44")),
                new BigDecimal("100"), null);

        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", new BigDecimal("100"),
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("20")),
                List.of(zeroStock));

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
    }

    @Test
    void noNutrientTargetFails() {
        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", new BigDecimal("100"),
                Map.of(),
                List.of(candidate("Soya", "1000", "1", "44")));

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
        assertThat(r.infeasibilityReason()).contains("No nutrient target");
    }

    @Test
    void unreachableTargetFailsWithClearMessage() {
        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", new BigDecimal("100"),
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("50")),
                List.of(candidate("Soya", "1000", "1", "44")));

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
        assertThat(r.infeasibilityReason()).contains("CRUDE_PROTEIN");
    }

    @Test
    void noCandidatesWithPositiveStockFails() {
        OptimizationInput input = new OptimizationInput(
                UUID.randomUUID(), ConsumerType.POULTRY, "CHICKEN",
                "MEAT", "STARTER", new BigDecimal("100"),
                Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("20")),
                List.of(new OptimizationInput.Candidate(
                        UUID.randomUUID(), "Empty", "KG", BigDecimal.ZERO,
                        new BigDecimal("1"),
                        Map.of(NutrientCode.CRUDE_PROTEIN, new BigDecimal("44")),
                        new BigDecimal("100"), null)));

        OptimizationResult r = optimizer.optimize(input);
        assertThat(r.feasible()).isFalse();
        assertThat(r.infeasibilityReason()).contains("positive on-hand stock");
    }
}