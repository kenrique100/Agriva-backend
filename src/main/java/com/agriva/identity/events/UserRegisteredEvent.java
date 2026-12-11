package com.agriva.identity.events;

import java.util.UUID;

public record UserRegisteredEvent(UUID userId, UUID farmId, String email, String role) {
}