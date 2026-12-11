package com.agriva.identity.port;

import java.util.UUID;

public interface FarmDeletionPort {

    void deleteFarmData(UUID farmId);
}