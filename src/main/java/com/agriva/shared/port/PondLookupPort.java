package com.agriva.shared.port;

import java.util.UUID;

public interface PondLookupPort {
    String getPondName(UUID farmId, UUID pondId);
}