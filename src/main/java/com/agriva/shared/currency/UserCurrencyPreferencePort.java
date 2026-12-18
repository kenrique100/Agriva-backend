package com.agriva.shared.currency;

import com.agriva.shared.models.enums.Currency;

import java.util.UUID;

public interface UserCurrencyPreferencePort {

    Currency getPreferredCurrency(UUID userId);
}