package com.agriva.shared.currency;

import com.agriva.shared.exception.CurrencyNotSupportedException;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DisplayCurrencyResolver {

    private final CurrencyConversionService conversionService;

    public Currency resolve(UUID userId, String requested) {
        if (requested != null && !requested.isBlank()) {
            return Currency.fromCode(requested)
                    .orElseThrow(() -> new CurrencyNotSupportedException(
                            "Unsupported display currency: " + requested));
        }
        return conversionService.getPreferredCurrency(userId);
    }
}