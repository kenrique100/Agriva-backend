package com.agriva.fishery.model.enums;

import lombok.Getter;

@Getter
public enum FishStage {
    FRY("Fry"),
    FINGERLING("Fingerling"),
    JUVENILE("Juvenile"),
    GROWER("Grower"),
    ADULT("Adult");

    private final String displayName;

    FishStage(String displayName) {
        this.displayName = displayName;
    }
}