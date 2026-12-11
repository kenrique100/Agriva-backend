package com.agriva.fishery.model.enums;

import lombok.Getter;

@Getter
public enum GrowthManagement {
    GOOD("Good"),
    HIGH_PRODUCTION("High production potential"),
    DEPENDS_ON_WATER_BODY("Depends on water body");

    private final String displayName;

    GrowthManagement(String displayName) {
        this.displayName = displayName;
    }

}