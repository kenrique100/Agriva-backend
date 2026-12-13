package com.agriva.feeding.ai;

import java.time.LocalDateTime;
import java.util.UUID;

public record FeedAiRequestEvent(
        UUID forecastId,
        UUID farmId,
        UUID userId,
        LocalDateTime requestedAt
) {}