package com.agriva.feeding.utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class FeedCodeGenerator {

    private static final DateTimeFormatter LOT_TS = DateTimeFormatter.ofPattern("yyyyMMdd");

    private FeedCodeGenerator() {}

    public static String generateLotCode(LocalDate productionDate) {
        LocalDate d = productionDate != null ? productionDate : LocalDate.now();
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 6).toUpperCase();
        return "LOT-" + d.format(LOT_TS) + "-" + suffix;
    }
}