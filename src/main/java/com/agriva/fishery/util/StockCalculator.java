package com.agriva.fishery.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class StockCalculator {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

    private StockCalculator() {}

    public static BigDecimal weightedAverage(BigDecimal oldWeight, long oldQty,
                                             BigDecimal newWeight, long newQty) {
        if (newWeight == null && oldWeight == null) return null;
        if (newWeight == null) return oldWeight;
        if (oldWeight == null || oldQty == 0L) return newWeight;
        long total = oldQty + newQty;
        if (total <= 0L) return newWeight;
        return oldWeight.multiply(BigDecimal.valueOf(oldQty))
                .add(newWeight.multiply(BigDecimal.valueOf(newQty)))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal biomassKg(BigDecimal averageWeightG, Long quantity) {
        if (averageWeightG == null || quantity == null || quantity <= 0L) return null;
        return averageWeightG.multiply(BigDecimal.valueOf(quantity))
                .divide(THOUSAND, 4, RoundingMode.HALF_UP);
    }
}