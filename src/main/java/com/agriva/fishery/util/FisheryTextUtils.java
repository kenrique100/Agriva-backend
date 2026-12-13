package com.agriva.fishery.util;

public final class FisheryTextUtils {

    private FisheryTextUtils() {}

    public static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}