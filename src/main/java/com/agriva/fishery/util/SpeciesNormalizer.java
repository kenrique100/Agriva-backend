package com.agriva.fishery.util;

public final class SpeciesNormalizer {

    private SpeciesNormalizer() {}

    public static String normalize(String species) {
        if (species == null) return null;
        String trimmed = species.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}