package com.agriva.shared.currency;

import com.agriva.shared.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExchangeRateQuote(
        Currency baseCurrency,
        Currency targetCurrency,
        BigDecimal exchangeRate,
        LocalDate rateDate,
        String provider
) {
}