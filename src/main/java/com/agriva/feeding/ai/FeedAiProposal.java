package com.agriva.feeding.ai;

import java.math.BigDecimal;
import java.util.List;

public record FeedAiProposal(
        String recommendation,
        List<IngredientLine> ingredientLines,
        List<String> warnings,
        List<String> assumptions
) {
    public record IngredientLine(
            String ingredientId,
            BigDecimal inclusionPercent,
            String reason
    ) {}
}