package com.agriva.shared.models.enums;

import java.util.Locale;
import java.util.Optional;

public enum Currency {
    USD,
    EUR,
    GBP,
    JPY,
    CAD,
    AUD,
    CHF,
    CNY,
    INR,
    NGN,
    GHS,
    ZAR,
    XAF,
    XOF,
    KES,
    UGX,
    TZS,
    RWF;

    public static Optional<Currency> fromCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Currency.valueOf(normalized));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public static boolean isSupported(String code) {
        return fromCode(code).isPresent();
    }

    public static String normalize(String code) {
        return fromCode(code).map(Enum::name).orElse(null);
    }
}