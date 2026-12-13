package com.agriva.feeding.ai;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.stream.Collectors;

@Component
public class FeedAiPromptFactory {

    public String build(FeedAiContext ctx) {
        String ingredientBlock = ctx.availableIngredients().stream()
                .map(i -> String.format(
                        "- id=%s | name=%s | unit=%s | stock=%s | costPerUnit=%s | CP%%=%s",
                        i.ingredientId(),
                        i.name(),
                        i.unit(),
                        plain(i.quantityOnHand()),
                        plain(i.costPerUnit()),
                        plain(i.crudeProteinPct())))
                .collect(Collectors.joining("\n"));

        String requirementBlock = (ctx.nutrientRequirements() == null
                || ctx.nutrientRequirements().isEmpty())
                ? "- (no species requirement profile available; use reasonable defaults and list them in assumptions)"
                : ctx.nutrientRequirements().stream()
                  .map(r -> String.format(
                          "- %s: min=%s, target=%s, max=%s, unit=%s",
                          r.nutrientCode(),
                          plain(r.minimum()),
                          plain(r.target()),
                          plain(r.maximum()),
                          r.unit()))
                  .collect(Collectors.joining("\n"));

        return """
                You are a feed formulation advisor for an African farm management system.
                Propose a feed formulation using ONLY the ingredients listed below.
                Never invent ingredient IDs, never invent stock quantities.
                Never exceed the available quantity of any ingredient.
                Return a JSON object with fields: recommendation (string),
                ingredientLines (array of {ingredientId, inclusionPercent, reason}),
                warnings (array of string), assumptions (array of string).
                The sum of inclusionPercent MUST equal exactly 100.00.

                PRODUCTION CONTEXT
                Consumer type: %s
                Species: %s
                Production type: %s
                Growth stage: %s
                Current headcount: %d
                Average weight (g): %s
                Biomass (kg): %s
                Target quantity (kg): %s

                NUTRIENT REQUIREMENTS
                %s

                AVAILABLE INGREDIENTS
                %s
                """.formatted(
                ctx.consumerType(),
                ctx.species(),
                ctx.productionType(),
                ctx.growthStage(),
                ctx.currentCount(),
                plain(ctx.averageWeightG()),
                plain(ctx.biomassKg()),
                plain(ctx.targetQuantityKg()),
                requirementBlock,
                ingredientBlock);
    }

    private static String plain(BigDecimal v) {
        return v == null ? "unknown" : v.stripTrailingZeros().toPlainString();
    }
}