package com.agriva.shared.port;

import java.util.UUID;

/**
 * Narrow port that lets the feeding module validate a {@code fisheryBatchId}
 * without depending on the fishery module's repositories. Implemented by
 * {@code FisheryBatchPortAdapter} in the fishery module.
 */
public interface FisheryBatchPort {
    boolean exists(UUID farmId, UUID batchId);
}