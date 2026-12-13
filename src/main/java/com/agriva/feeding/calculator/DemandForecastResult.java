package com.agriva.feeding.calculator;

import java.math.BigDecimal;
import java.util.List;

public record DemandForecastResult(
        BigDecimal totalFeedKg,
        int totalDays,
        BigDecimal averageDailyFeedKg,
        List<GrowthStageResult> stages,
        String algorithmVersion,
        List<WeeklyFeedProjection> weeklyBreakdown,
        List<MonthlyFeedProjection> monthlyBreakdown,
        List<String> assumptions,
        boolean feedShortageFlag,
        BigDecimal estimatedAvailableKg
) {

    public DemandForecastResult(BigDecimal totalFeedKg, int totalDays,
                                BigDecimal averageDailyFeedKg,
                                List<GrowthStageResult> stages,
                                String algorithmVersion) {
        this(totalFeedKg, totalDays, averageDailyFeedKg, stages, algorithmVersion,
                List.of(), List.of(), List.of(), false, null);
    }
}