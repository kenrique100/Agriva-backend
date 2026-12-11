package com.agriva.shared.events;

import java.util.UUID;

public record FarmDeletedEvent(UUID farmId) {}