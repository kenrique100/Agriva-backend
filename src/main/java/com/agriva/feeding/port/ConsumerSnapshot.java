package com.agriva.feeding.port;

import java.math.BigDecimal;
import java.util.UUID;

public record ConsumerSnapshot(
        UUID consumerId,
        String displayName,
        long headcount,
        String stage,
        BigDecimal biomassKg,
        UUID fisheryBatchId
) {
    public ConsumerSnapshot(UUID consumerId, String displayName, long headcount, String stage) {
        this(consumerId, displayName, headcount, stage, null, null);
    }

    public ConsumerSnapshot {
        if (consumerId == null) throw new IllegalArgumentException("consumerId is required");
        if (displayName == null || displayName.isBlank())
            throw new IllegalArgumentException("displayName is required");
        if (headcount < 0) throw new IllegalArgumentException("headcount must be >= 0");
        if (biomassKg != null && biomassKg.signum() < 0)
            throw new IllegalArgumentException("biomassKg must be >= 0");
    }
}