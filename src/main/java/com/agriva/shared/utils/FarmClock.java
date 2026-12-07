package com.agriva.shared.utils;

import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Component
public class FarmClock {
    // For now, defaulting to UTC as a safe baseline.
    public LocalDate today(UUID farmId) {
        return LocalDate.now(ZoneId.of("UTC"));
    }
}