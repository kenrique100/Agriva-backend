package com.agriva.fishery.model.enums;

public enum InvestmentBand {
    LOW_MEDIUM("Low–medium"),
    MEDIUM("Medium"),
    MEDIUM_HIGH("Medium–high"),
    HIGH("High"),
    VERY_HIGH("Very high");

    private final String displayName;

    InvestmentBand(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}