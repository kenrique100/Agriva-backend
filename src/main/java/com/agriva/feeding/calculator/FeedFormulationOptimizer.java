package com.agriva.feeding.calculator;

import com.agriva.feeding.model.enums.NutrientCode;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Component
public class FeedFormulationOptimizer {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TEN = BigDecimal.TEN;
    private static final int SCALE = 4;
    private static final int MAX_ITERATIONS = 200;
    private static final BigDecimal TARGET_TOLERANCE_FRACTION = new BigDecimal("0.01");

    public OptimizationResult optimize(OptimizationInput input) {
        BigDecimal totalKg = input.targetQuantityKg();
        if (totalKg == null || totalKg.signum() <= 0) {
            return OptimizationResult.failure("targetQuantityKg must be positive");
        }
        if (input.candidates() == null || input.candidates().isEmpty()) {
            return OptimizationResult.failure(
                    "No ingredients available for this farm / species / stage");
        }

        List<OptimizationInput.Candidate> candidates = new ArrayList<>(input.candidates());
        candidates.removeIf(c -> c.availableQty() == null || c.availableQty().signum() <= 0);
        if (candidates.isEmpty()) {
            return OptimizationResult.failure(
                    "No ingredients have positive on-hand stock");
        }

        Map<NutrientCode, BigDecimal> targets = input.nutrientTargetsPct();
        NutrientCode bindingNutrient = pickBindingNutrient(targets);
        if (bindingNutrient == null) {
            return OptimizationResult.failure(
                    "No nutrient target specified — cannot optimize");
        }
        BigDecimal targetAmountG = gramsFromPct(targets.get(bindingNutrient), totalKg);

        Map<UUID, BigDecimal> allocationKg = new LinkedHashMap<>();
        BigDecimal allocatedKg = BigDecimal.ZERO;
        BigDecimal achievedAmountG = BigDecimal.ZERO;

        List<OptimizationInput.Candidate> byEfficiency = candidates.stream()
                .sorted(Comparator
                        .comparing((OptimizationInput.Candidate c) -> efficiency(c, bindingNutrient))
                        .reversed()
                        .thenComparing(OptimizationInput.Candidate::name))
                .toList();

        int iterations = 0;
        while (achievedAmountG.compareTo(targetAmountG) < 0
                && iterations++ < MAX_ITERATIONS) {
            OptimizationInput.Candidate pick = null;
            BigDecimal pickMaxKg = BigDecimal.ZERO;
            for (OptimizationInput.Candidate c : byEfficiency) {
                BigDecimal already = allocationKg.getOrDefault(c.ingredientId(), BigDecimal.ZERO);
                BigDecimal maxKg = c.availableQty()
                        .min(totalKg.multiply(c.maxInclusionPct())
                                .divide(HUNDRED, SCALE, RoundingMode.HALF_UP))
                        .subtract(already);
                if (maxKg.signum() > 0) {
                    pick = c;
                    pickMaxKg = maxKg;
                    break;
                }
            }
            if (pick == null) break;

            BigDecimal perKg = pick.nutrientProfile()
                    .getOrDefault(bindingNutrient, BigDecimal.ZERO);
            if (perKg.signum() <= 0) break;

            BigDecimal gramsPerKg = perKg.multiply(TEN);

            BigDecimal gramsDeficit = targetAmountG.subtract(achievedAmountG);
            BigDecimal neededKg = gramsDeficit.divide(gramsPerKg, SCALE, RoundingMode.HALF_UP);
            BigDecimal take = neededKg.min(pickMaxKg)
                    .min(totalKg.subtract(allocatedKg));

            if (take.signum() <= 0) break;

            allocationKg.merge(pick.ingredientId(), take, BigDecimal::add);
            allocatedKg = allocatedKg.add(take);
            achievedAmountG = achievedAmountG.add(take.multiply(gramsPerKg));
        }

        BigDecimal tolerance = targetAmountG.multiply(TARGET_TOLERANCE_FRACTION);
        if (achievedAmountG.add(tolerance).compareTo(targetAmountG) < 0) {
            return OptimizationResult.failure(String.format(
                    "Cannot meet %s target of %s%% (achieved only %s%% with available stock)",
                    bindingNutrient,
                    targets.get(bindingNutrient).toPlainString(),
                    pct(achievedAmountG, totalKg).toPlainString()));
        }

        BigDecimal remaining = totalKg.subtract(allocatedKg);
        List<OptimizationInput.Candidate> byCost = candidates.stream()
                .sorted(Comparator.comparing(OptimizationInput.Candidate::costPerUnit,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(OptimizationInput.Candidate::name))
                .toList();

        for (OptimizationInput.Candidate c : byCost) {
            if (remaining.signum() <= 0) break;
            BigDecimal already = allocationKg.getOrDefault(c.ingredientId(), BigDecimal.ZERO);
            BigDecimal maxKg = c.availableQty()
                    .min(totalKg.multiply(c.maxInclusionPct())
                            .divide(HUNDRED, SCALE, RoundingMode.HALF_UP))
                    .subtract(already);
            BigDecimal take = remaining.min(maxKg);
            if (take.signum() > 0) {
                allocationKg.merge(c.ingredientId(), take, BigDecimal::add);
                allocatedKg = allocatedKg.add(take);
                remaining = remaining.subtract(take);
            }
        }

        if (remaining.signum() > 0) {
            return OptimizationResult.failure(String.format(
                    "Cannot fill the recipe — %s kg short of target %s kg",
                    remaining.toPlainString(), totalKg.toPlainString()));
        }

        List<OptimizationResult.OptimizedLine> lines = new ArrayList<>();
        BigDecimal totalCost = BigDecimal.ZERO;
        Map<NutrientCode, BigDecimal> actualGrams = new EnumMap<>(NutrientCode.class);

        for (Map.Entry<UUID, BigDecimal> e : allocationKg.entrySet()) {
            OptimizationInput.Candidate c = candidates.stream()
                    .filter(x -> x.ingredientId().equals(e.getKey()))
                    .findFirst().orElseThrow();

            BigDecimal pct = e.getValue().multiply(HUNDRED)
                    .divide(totalKg, SCALE, RoundingMode.HALF_UP);
            BigDecimal unitCost = c.costPerUnit() == null ? BigDecimal.ZERO : c.costPerUnit();
            totalCost = totalCost.add(unitCost.multiply(e.getValue()));

            lines.add(new OptimizationResult.OptimizedLine(
                    c.ingredientId(),
                    e.getValue().setScale(SCALE, RoundingMode.HALF_UP),
                    pct,
                    unitCost));

            for (NutrientCode code : input.nutrientTargetsPct().keySet()) {
                BigDecimal perKg = c.nutrientProfile().getOrDefault(code, BigDecimal.ZERO);
                actualGrams.merge(code, e.getValue().multiply(perKg.multiply(TEN)),
                        BigDecimal::add);
            }
        }

        Map<NutrientCode, BigDecimal> actualPct = new EnumMap<>(NutrientCode.class);
        actualGrams.forEach((code, grams) -> actualPct.put(code, pct(grams, totalKg)));

        List<String> warnings = new ArrayList<>();
        targets.forEach((code, target) -> {
            BigDecimal actual = actualPct.getOrDefault(code, BigDecimal.ZERO);
            if (actual.compareTo(target) < 0) {
                warnings.add(String.format(
                        "%s below target: %s%% < %s%%",
                        code, actual.toPlainString(), target.toPlainString()));
            }
        });

        return new OptimizationResult(
                true, null, lines, totalKg,
                totalCost.setScale(SCALE, RoundingMode.HALF_UP),
                actualPct, warnings);
    }

    private static NutrientCode pickBindingNutrient(Map<NutrientCode, BigDecimal> targets) {
        return targets.entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue().signum() > 0)
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private static BigDecimal efficiency(OptimizationInput.Candidate c, NutrientCode code) {
        BigDecimal perKg = c.nutrientProfile().getOrDefault(code, BigDecimal.ZERO);
        if (perKg.signum() <= 0) return BigDecimal.ZERO;

        BigDecimal cost = c.costPerUnit() == null || c.costPerUnit().signum() <= 0
                ? BigDecimal.ONE
                : c.costPerUnit();

        return perKg.divide(cost, SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal gramsFromPct(BigDecimal pctOfTotal, BigDecimal totalKg) {
        if (pctOfTotal == null) return BigDecimal.ZERO;
        return pctOfTotal.multiply(totalKg).multiply(TEN);
    }

    private static BigDecimal pct(BigDecimal grams, BigDecimal totalKg) {
        if (totalKg.signum() <= 0) return BigDecimal.ZERO;
        return grams.divide(totalKg.multiply(TEN), SCALE, RoundingMode.HALF_UP);
    }
}