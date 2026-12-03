package com.agriva.fishery.model.enums;

/**
 * Operational complexity for a pond type. Informational only.
 */
public enum ManagementComplexity {
    MEDIUM("Medium"),
    MEDIUM_HIGH("Medium–high"),
    HIGH("High"),
    VERY_HIGH("Very high");

    private final String displayName;

    ManagementComplexity(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}