package com.agriva.shared.port;

import java.util.UUID;

public interface FisheryBatchPort {
    boolean exists(UUID farmId, UUID batchId);
}