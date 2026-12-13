package com.agriva.fishery.model.enums;

import lombok.Getter;

@Getter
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

}