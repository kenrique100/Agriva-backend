package com.agriva.feeding.ai;

import com.agriva.feeding.port.ConsumerType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SpeciesGrowthFallback {

    private SpeciesGrowthFallback() {}

    private static final Map<String, Double> FCR = Map.ofEntries(
            Map.entry("TILAPIA", 1.6),
            Map.entry("CATFISH", 1.4),
            Map.entry("CARP", 2.0),
            Map.entry("TROUT", 1.1),
            Map.entry("SEABASS", 1.5),
            Map.entry("SALMON", 1.2),
            Map.entry("BROILER", 1.7),
            Map.entry("LAYER", 2.1),
            Map.entry("TURKEY", 2.6),
            Map.entry("DUCK", 2.4),
            Map.entry("QUAIL", 2.8),
            Map.entry("CHICKEN", 2.2)
    );

    /** Days needed per kg of weight gain. */
    private static final Map<String, Double> DAYS_PER_KG_GAIN = Map.ofEntries(
            Map.entry("TILAPIA", 240.0),
            Map.entry("CATFISH", 60.0),
            Map.entry("CARP", 260.0),
            Map.entry("TROUT", 180.0),
            Map.entry("SEABASS", 160.0),
            Map.entry("SALMON", 180.0),
            Map.entry("BROILER", 25.0),
            Map.entry("LAYER", 70.0),
            Map.entry("TURKEY", 30.0),
            Map.entry("DUCK", 35.0),
            Map.entry("QUAIL", 20.0),
            Map.entry("CHICKEN", 30.0)
    );

    /** Default growth-stage names per consumer type. */
    private static final Map<ConsumerType, String[]> STAGE_NAMES = Map.of(
            ConsumerType.FISHERY, new String[]{"JUVENILE", "GROWER", "FINISHER"},
            ConsumerType.POULTRY, new String[]{"STARTER", "GROWER", "FINISHER"}
    );

    private static final int[] FEEDING_TIMES_FISHERY = {3, 2, 2};
    private static final int[] FEEDING_TIMES_POULTRY = {4, 3, 2};

    public record GrowthStage(
            String stageName,
            BigDecimal startWeightKg,
            BigDecimal endWeightKg,
            int daysInStage,
            BigDecimal feedConsumedKg,
            BigDecimal dailyFeedRequirementKg,
            int feedingTimesPerDay
    ) {}

    public record Result(
            List<GrowthStage> stages,
            BigDecimal totalFeedKg,
            int totalDays,
            BigDecimal averageDailyFeedKg,
            String algorithmVersion
    ) {}

    public static Result calculate(ConsumerType consumerType,
                                   String species,
                                   int headCount,
                                   BigDecimal initialWeightKg,
                                   BigDecimal targetWeightKg) {
        String sp = species == null ? "" : species.trim().toUpperCase(Locale.ROOT);
        double fcr = FCR.getOrDefault(sp, 1.8);
        double daysPerKg = DAYS_PER_KG_GAIN.getOrDefault(sp, 120.0);

        BigDecimal weightGain = targetWeightKg.subtract(initialWeightKg);
        if (weightGain.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Target weight must be greater than initial weight");
        }

        int totalDays = (int) Math.max(7, Math.ceil(weightGain.doubleValue() * daysPerKg));

        BigDecimal totalGainKg = weightGain.multiply(BigDecimal.valueOf(headCount));
        BigDecimal totalFeedKg = totalGainKg.multiply(BigDecimal.valueOf(fcr))
                .setScale(4, RoundingMode.HALF_UP);

        // Split weight gain into 3 bands (33% / 33% / 34%)
        BigDecimal w1 = initialWeightKg.add(weightGain.multiply(new BigDecimal("0.33")));
        BigDecimal w2 = initialWeightKg.add(weightGain.multiply(new BigDecimal("0.66")));

        BigDecimal g1 = w1.subtract(initialWeightKg);
        BigDecimal g2 = w2.subtract(w1);

        int d1 = (int) Math.max(1, Math.ceil(g1.doubleValue() * daysPerKg));
        int d2 = (int) Math.max(1, Math.ceil(g2.doubleValue() * daysPerKg));
        int d3 = Math.max(1, totalDays - d1 - d2);

        // Feed distribution proportional to weight gain
        BigDecimal f1 = totalFeedKg.multiply(g1).divide(weightGain, 4, RoundingMode.HALF_UP);
        BigDecimal f2 = totalFeedKg.multiply(g2).divide(weightGain, 4, RoundingMode.HALF_UP);
        BigDecimal f3 = totalFeedKg.subtract(f1).subtract(f2);

        String[] names = STAGE_NAMES.getOrDefault(consumerType,
                new String[]{"STAGE_1", "STAGE_2", "STAGE_3"});
        int[] ft = consumerType == ConsumerType.POULTRY
                ? FEEDING_TIMES_POULTRY : FEEDING_TIMES_FISHERY;

        BigDecimal hc = BigDecimal.valueOf(Math.max(1, headCount));

        List<GrowthStage> stages = new ArrayList<>();
        stages.add(stage(names[0], initialWeightKg, w1, d1, f1, hc, ft[0]));
        stages.add(stage(names[1], w1, w2, d2, f2, hc, ft[1]));
        stages.add(stage(names[2], w2, targetWeightKg, d3, f3, hc, ft[2]));

        BigDecimal avgDaily = totalFeedKg.divide(BigDecimal.valueOf(totalDays), 4, RoundingMode.HALF_UP);

        return new Result(stages, totalFeedKg, totalDays, avgDaily, "fallback-v1-" + sp);
    }

    private static GrowthStage stage(String name, BigDecimal start, BigDecimal end,
                                     int days, BigDecimal feedTotal,
                                     BigDecimal headCount, int feedingTimes) {
        BigDecimal perHead = feedTotal.divide(headCount, 6, RoundingMode.HALF_UP);
        BigDecimal daily = perHead.divide(BigDecimal.valueOf(Math.max(1, days)), 6, RoundingMode.HALF_UP);
        return new GrowthStage(name, start, end, days, perHead, daily, feedingTimes);
    }
}