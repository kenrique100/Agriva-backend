package com.agriva.shared.currency;

import com.agriva.shared.models.enums.Currency;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public interface CurrencyConversionService {

    CurrencyConversionResult convert(BigDecimal amount, Currency from, Currency to);

    Map<Currency, CurrencyConversionResult> convertBatch(
            Map<Currency, BigDecimal> amountsByCurrency,
            Currency target);

    Currency getPreferredCurrency(UUID userId);

    ExchangeRateQuote getRate(Currency base, Currency target);
}