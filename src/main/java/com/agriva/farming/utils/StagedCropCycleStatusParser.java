package com.agriva.farming.utils;

import com.agriva.farming.model.enums.StagedCropCycleStatus;
import com.agriva.shared.exception.BusinessException;

import java.util.Locale;

public final class StagedCropCycleStatusParser {

    private StagedCropCycleStatusParser() {}

    public static StagedCropCycleStatus parse(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return StagedCropCycleStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid staging status: " + raw);
        }
    }
}