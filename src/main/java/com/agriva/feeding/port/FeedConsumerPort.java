package com.agriva.feeding.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FeedConsumerPort {

    ConsumerType consumerType();

    Optional<ConsumerSnapshot> snapshot(UUID farmId, UUID consumerId);

    default List<ConsumerSnapshot> cohortSnapshots(UUID farmId, UUID facilityId) {
        return snapshot(farmId, facilityId).map(List::of).orElseGet(List::of);
    }

    default Optional<UUID> resolveConsumerIdByDisplayName(UUID farmId, String displayName) {
        return Optional.empty();
    }
}