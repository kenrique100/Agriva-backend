package com.agriva.shared.port;

import java.util.UUID;

public interface PondLookupPort {

    String getPondName(UUID farmId, UUID pondId);

    default boolean belongsToFarm(UUID farmId, UUID pondId) {
        return getPondName(farmId, pondId) != null;
    }
}