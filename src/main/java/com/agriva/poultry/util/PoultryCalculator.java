package com.agriva.poultry.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PoultryCalculator {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

    private PoultryCalculator() {}

    public static BigDecimal biomassKg(BigDecimal averageWeightG, Long count) {
        if (averageWeightG == null || count == null || count <= 0) return null;
        return averageWeightG.multiply(BigDecimal.valueOf(count))
                .divide(THOUSAND, 4, RoundingMode.HALF_UP);
    }

    public static BigDecimal fcr(BigDecimal feedKg, BigDecimal weightGainKg) {
        if (feedKg == null || weightGainKg == null || weightGainKg.signum() <= 0) return null;
        return feedKg.divide(weightGainKg, 4, RoundingMode.HALF_UP);
    }
}