package com.agriva.identity.events;

import java.util.UUID;

public record UserDeletedEvent(UUID userId, UUID farmId) {
}