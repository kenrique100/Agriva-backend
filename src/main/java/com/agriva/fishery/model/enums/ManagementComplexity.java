package com.agriva.fishery.model.enums;

import lombok.Getter;

/**
 * Operational complexity for a pond type. Informational only.
 */
@Getter
public enum ManagementComplexity {
    MEDIUM("Medium"),
    MEDIUM_HIGH("Medium–high"),
    HIGH("High"),
    VERY_HIGH("Very high");

    private final String displayName;

    ManagementComplexity(String displayName) {
        this.displayName = displayName;
    }

}