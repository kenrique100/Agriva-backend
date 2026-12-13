package com.agriva.feeding.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class FeedJsonSerializer {

    private final ObjectMapper objectMapper;

    public String serialize(Object o) {
        if (o == null) return null;
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            log.warn("Failed to serialize: {}", e.getMessage());
            return null;
        }
    }

    public String serializeOrThrow(Object o, String errorContext) {
        if (o == null) return null;
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalArgumentException(errorContext + ": " + e.getMessage(), e);
        }
    }

    public String serializeNutrientSummary(BigDecimal targetCp, BigDecimal computedCp) {
        if (computedCp == null) return null;
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "targetCp", targetCp == null ? BigDecimal.ZERO : targetCp,
                    "computedCp", computedCp));
        } catch (Exception e) {
            log.warn("Failed to serialize nutrient summary: {}", e.getMessage());
            return null;
        }
    }
}