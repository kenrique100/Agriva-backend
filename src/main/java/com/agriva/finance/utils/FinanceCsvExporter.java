package com.agriva.finance.utils;

import org.springframework.stereotype.Component;

@Component
public class FinanceCsvExporter {

    public String escape(String value) {
        if (value == null) return "";
        char first = value.isEmpty() ? 0 : value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@'
                || first == '\t' || first == '\r') {
            value = "'" + value;
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}