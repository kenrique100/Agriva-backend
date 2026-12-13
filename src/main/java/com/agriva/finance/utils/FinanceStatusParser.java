package com.agriva.finance.utils;

import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.enums.StagedStatus;

import java.util.Locale;

public final class FinanceStatusParser {

    private FinanceStatusParser() {
    }

    public static StagedStatus parseStagedStatus(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        try {
            return StagedStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid staging status: " + raw);
        }
    }
}