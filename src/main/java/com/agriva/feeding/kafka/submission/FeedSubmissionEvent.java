package com.agriva.feeding.kafka.submission;

import java.time.LocalDateTime;
import java.util.UUID;

public record FeedSubmissionEvent(
        FeedSubmissionType type,
        UUID submissionId,
        UUID farmId,
        UUID submittedByUserId,
        String submittedByEmail,
        String payloadJson,
        LocalDateTime submittedAt,
        UUID batchId,
        Integer rowNumber
) {}