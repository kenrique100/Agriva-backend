package com.agriva.shared.currency;

import com.agriva.shared.models.enums.Currency;

public interface ExchangeRateProvider {

    ExchangeRateQuote fetchRate(Currency base, Currency target);
}