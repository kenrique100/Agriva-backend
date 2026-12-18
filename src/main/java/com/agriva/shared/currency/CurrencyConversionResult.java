package com.agriva.shared.currency;

import com.agriva.shared.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CurrencyConversionResult(
        BigDecimal originalAmount,
        Currency originalCurrency,
        BigDecimal convertedAmount,
        Currency displayCurrency,
        BigDecimal exchangeRate,
        LocalDate exchangeRateDate,
        String provider,
        boolean conversionAvailable
) {
}