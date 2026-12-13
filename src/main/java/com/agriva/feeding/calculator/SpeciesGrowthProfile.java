package com.agriva.feeding.calculator;

import java.math.BigDecimal;
import java.util.List;

public record SpeciesGrowthProfile(
        String algorithmVersion,
        String displayName,
        List<Stage> stages
) {
    public record Stage(
            String stageName,
            int days,
            BigDecimal startWeightKg,
            BigDecimal endWeightKg,
            BigDecimal dailyFeedPerBirdKg,
            int feedingsPerDay
    ) {}
}