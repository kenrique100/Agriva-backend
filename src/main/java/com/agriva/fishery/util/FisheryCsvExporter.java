package com.agriva.fishery.util;

public final class FisheryCsvExporter {

    private FisheryCsvExporter() {}

    public static String escape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}