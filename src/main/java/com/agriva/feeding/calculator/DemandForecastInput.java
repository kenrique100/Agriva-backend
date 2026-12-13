package com.agriva.feeding.calculator;

import com.agriva.feeding.port.ConsumerType;

import java.math.BigDecimal;
import java.util.UUID;

public record DemandForecastInput(
        UUID farmId,
        String species,
        int headCount,
        BigDecimal initialWeightKg,
        BigDecimal targetWeightKg,
        BigDecimal waterTemperatureC,
        BigDecimal targetCpValue,
        UUID formulaTemplateId,
        ConsumerType consumerType,
        String productionType,
        String growthStage,
        Integer forecastPeriodDays,
        BigDecimal historicalDailyFeedKg
) {

    public DemandForecastInput(UUID farmId, String species, int headCount,
                               BigDecimal initialWeightKg, BigDecimal targetWeightKg,
                               BigDecimal waterTemperatureC, BigDecimal targetCpValue,
                               UUID formulaTemplateId) {
        this(farmId, species, headCount, initialWeightKg, targetWeightKg,
                waterTemperatureC, targetCpValue, formulaTemplateId,
                ConsumerType.FISHERY, null, null, null, null);
    }
}