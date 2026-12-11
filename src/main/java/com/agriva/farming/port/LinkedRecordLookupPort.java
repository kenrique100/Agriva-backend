package com.agriva.farming.port;

import java.util.UUID;

public interface LinkedRecordLookupPort {

    default boolean expenseBelongsToFarm(UUID farmId, UUID expenseId) {
        return farmId != null && expenseId != null;
    }

    default boolean taskBelongsToFarm(UUID farmId, UUID taskId) {
        return farmId != null && taskId != null;
    }

    default boolean incomeBelongsToFarm(UUID farmId, UUID incomeId) {
        return farmId != null && incomeId != null;
    }
}