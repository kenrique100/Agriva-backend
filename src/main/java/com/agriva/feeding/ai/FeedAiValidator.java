package com.agriva.feeding.ai;

import com.agriva.feeding.model.enums.NutrientCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class FeedAiValidator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TOLERANCE = new BigDecimal("0.5");

    public List<String> validate(FeedAiContext ctx, FeedAiProposal proposal) {
        List<String> errors = new ArrayList<>();

        Map<String, FeedAiContext.AvailableIngredientLine> byId =
                ctx.availableIngredients().stream()
                        .collect(Collectors.toMap(
                                i -> i.ingredientId().toString(), Function.identity(),
                                (a, b) -> a));

        BigDecimal totalPercent = BigDecimal.ZERO;
        Map<String, BigDecimal> includedPercentById = new HashMap<>();

        for (FeedAiProposal.IngredientLine line : proposal.ingredientLines()) {
            if (line.ingredientId() == null || !byId.containsKey(line.ingredientId())) {
                errors.add("Unknown ingredientId in AI proposal: " + line.ingredientId());
                continue;
            }
            if (line.inclusionPercent() == null
                    || line.inclusionPercent().signum() <= 0
                    || line.inclusionPercent().compareTo(HUNDRED) > 0) {
                errors.add("Invalid inclusionPercent for " + line.ingredientId()
                        + ": " + line.inclusionPercent());
                continue;
            }
            totalPercent = totalPercent.add(line.inclusionPercent());
            includedPercentById.merge(line.ingredientId(), line.inclusionPercent(), BigDecimal::add);
        }

        if (totalPercent.subtract(HUNDRED).abs().compareTo(TOLERANCE) > 0) {
            errors.add("Inclusion percentages sum to " + totalPercent.toPlainString()
                    + " — expected 100.00");
        }

        if (ctx.nutrientRequirements() != null) {
            for (FeedAiContext.NutrientRequirementLine req : ctx.nutrientRequirements()) {
                if (req.nutrientCode() != NutrientCode.CRUDE_PROTEIN) continue;
                if (req.minimum() == null || req.minimum().signum() <= 0) continue;
                BigDecimal achievedCp = computeCrudeProtein(includedPercentById, byId);
                if (achievedCp != null && achievedCp.compareTo(req.minimum()) < 0) {
                    errors.add("Achieved crude protein " + achievedCp.toPlainString()
                            + "% is below the minimum " + req.minimum().toPlainString() + "%");
                }
            }
        }
        return errors;
    }

    private BigDecimal computeCrudeProtein(Map<String, BigDecimal> percentById,
                                           Map<String, FeedAiContext.AvailableIngredientLine> byId) {
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal totalPct = BigDecimal.ZERO;
        for (var e : percentById.entrySet()) {
            FeedAiContext.AvailableIngredientLine ing = byId.get(e.getKey());
            if (ing == null || ing.crudeProteinPct() == null) continue;
            weightedSum = weightedSum.add(e.getValue().multiply(ing.crudeProteinPct()));
            totalPct = totalPct.add(e.getValue());
        }
        if (totalPct.signum() == 0) return null;
        return weightedSum.divide(totalPct, 4, RoundingMode.HALF_UP);
    }
}