package com.agriva.fishery.model.enums;

import lombok.Getter;

/**
 * Canonical fish growth stage. Bands are configured in
 * {@code agriva.fishery.stages.*} and applied by {@code FishStageResolver};
 * this enum only names the values and provides the FINISHER alias that
 * forecasters already use.
 */
@Getter
public enum FishStage {
    FRY("Fry"),
    FINGERLING("Fingerling"),
    JUVENILE("Juvenile"),
    GROWER("Grower"),
    ADULT("Adult");

    public static final String LEGACY_FINISHER = "FINISHER";

    private final String displayName;

    FishStage(String displayName) {
        this.displayName = displayName;
    }

    public static FishStage fromLegacyName(String name) {
        if (name == null || name.isBlank()) return null;
        String normalized = name.trim().toUpperCase();
        if (LEGACY_FINISHER.equals(normalized)) return ADULT;
        try {
            return valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}