package com.agriva.poultry.model.enums;

import lombok.Getter;

@Getter
public enum PoultrySpecies {
    CHICKEN("Chicken"),
    TURKEY("Turkey"),
    DUCK("Duck"),
    GOOSE("Goose"),
    GUINEA_FOWL("Guinea fowl"),
    QUAIL("Quail"),
    PIGEON("Pigeon"),
    OSTRICH("Ostrich"),
    OTHER("Other");

    private final String displayName;

    PoultrySpecies(String displayName) {
        this.displayName = displayName;
    }

    public static PoultrySpecies fromString(String s) {
        if (s == null || s.isBlank()) return null;
        String normalized = s.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        for (PoultrySpecies v : values()) {
            if (v.name().equals(normalized)) return v;
        }
        return null;
    }
}