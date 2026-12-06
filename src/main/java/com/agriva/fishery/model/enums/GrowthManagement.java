package com.agriva.fishery.model.enums;

public enum GrowthManagement {
    GOOD("Good"),
    HIGH_PRODUCTION("High production potential"),
    DEPENDS_ON_WATER_BODY("Depends on water body");

    private final String displayName;

    GrowthManagement(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}