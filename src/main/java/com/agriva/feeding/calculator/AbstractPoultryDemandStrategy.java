package com.agriva.feeding.calculator;

import com.agriva.shared.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public abstract class AbstractPoultryDemandStrategy implements DemandForecastStrategy {

    protected static final int SCALE = 4;

    protected abstract SpeciesGrowthProfile profile();

    @Override
    public DemandForecastResult calculate(DemandForecastInput input) {
        SpeciesGrowthProfile profile = profile();
        BigDecimal initial = input.initialWeightKg();
        BigDecimal target = input.targetWeightKg();
        BigDecimal headCount = resolveHeadCount(input);

        if (initial == null || target == null || initial.signum() <= 0 || target.signum() <= 0) {
            throw new BusinessException("Initial and target weight must be positive");
        }
        if (target.compareTo(initial) <= 0) {
            throw new BusinessException("Target weight must exceed initial weight");
        }
        if (headCount.signum() <= 0) {
            throw new BusinessException("Head count must be positive");
        }

        List<GrowthStageResult> stageResults = new ArrayList<>();
        List<String> assumptions = new ArrayList<>();
        assumptions.add("Species profile: " + profile.displayName());
        assumptions.add("Algorithm: " + profile.algorithmVersion());
        assumptions.add("Forecast starts today; weekly/monthly buckets are calendar-based");

        int dayCursor = 0;
        BigDecimal totalFeedKg = BigDecimal.ZERO;
        Map<Integer, BigDecimal> weeklyFeed = new TreeMap<>();
        Map<Integer, Integer> weeklyCount = new TreeMap<>();
        Map<Integer, BigDecimal> monthlyFeed = new TreeMap<>();

        for (SpeciesGrowthProfile.Stage stage : profile.stages()) {
            if (target.compareTo(stage.startWeightKg()) <= 0) break;
            if (initial.compareTo(stage.endWeightKg()) >= 0) continue;

            BigDecimal stageStart = stage.startWeightKg().max(initial);
            BigDecimal stageEnd = stage.endWeightKg().min(target);
            if (stageStart.compareTo(stageEnd) >= 0) continue;

            BigDecimal fullGain = stage.endWeightKg().subtract(stage.startWeightKg());
            BigDecimal actualGain = stageEnd.subtract(stageStart);
            BigDecimal fraction = fullGain.signum() == 0
                    ? BigDecimal.ONE
                    : actualGain.divide(fullGain, SCALE, RoundingMode.HALF_UP);

            int actualDays = calculateActualDays(fraction, stage.days());

            BigDecimal totalStageFeed = stage.dailyFeedPerBirdKg()
                    .multiply(BigDecimal.valueOf(actualDays))
                    .multiply(headCount)
                    .setScale(SCALE, RoundingMode.HALF_UP);

            stageResults.add(new GrowthStageResult(
                    stage.stageName(),
                    stageStart,
                    stageEnd,
                    actualDays,
                    totalStageFeed,
                    stage.dailyFeedPerBirdKg(),
                    stage.feedingsPerDay()));

            for (int d = 0; d < actualDays; d++) {
                BigDecimal dailyForBird = stage.dailyFeedPerBirdKg();
                BigDecimal totalDaily = dailyForBird.multiply(headCount)
                        .setScale(SCALE, RoundingMode.HALF_UP);
                int week = (dayCursor / 7) + 1;
                int month = (dayCursor / 30) + 1;
                weeklyFeed.merge(week, totalDaily, BigDecimal::add);
                weeklyCount.merge(week, stage.feedingsPerDay(), Integer::sum);
                monthlyFeed.merge(month, totalDaily, BigDecimal::add);
                dayCursor++;
            }

            totalFeedKg = totalFeedKg.add(totalStageFeed);
        }

        if (dayCursor == 0) {
            throw new BusinessException(
                    "No growth stage matched the requested weight range ["
                            + initial.toPlainString() + " → "
                            + target.toPlainString() + "] kg for profile "
                            + profile.displayName());
        }

        BigDecimal avgDaily = totalFeedKg.divide(
                BigDecimal.valueOf(dayCursor), SCALE, RoundingMode.HALF_UP);

        List<WeeklyFeedProjection> weekly = weeklyFeed.entrySet().stream()
                .map(e -> new WeeklyFeedProjection(
                        e.getKey(),
                        e.getValue().setScale(SCALE, RoundingMode.HALF_UP),
                        weeklyCount.getOrDefault(e.getKey(), 0)))
                .toList();

        List<MonthlyFeedProjection> monthly = monthlyFeed.entrySet().stream()
                .map(e -> new MonthlyFeedProjection(
                        e.getKey(),
                        e.getValue().setScale(SCALE, RoundingMode.HALF_UP)))
                .toList();

        return new DemandForecastResult(
                totalFeedKg.setScale(SCALE, RoundingMode.HALF_UP),
                dayCursor,
                avgDaily,
                stageResults,
                profile.algorithmVersion(),
                weekly,
                monthly,
                assumptions,
                false,
                null);
    }

    private static BigDecimal resolveHeadCount(DemandForecastInput input) {
        return BigDecimal.valueOf(input.headCount());
    }

    private static int calculateActualDays(BigDecimal fraction, int stageDays) {
        int actualDays = fraction.multiply(BigDecimal.valueOf(stageDays))
                .setScale(0, RoundingMode.CEILING)
                .intValue();
        return actualDays <= 0 ? 1 : actualDays;
    }
}