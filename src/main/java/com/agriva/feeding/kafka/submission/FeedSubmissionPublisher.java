package com.agriva.feeding.kafka.submission;

import com.agriva.shared.kafka.KafkaPublishService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FeedSubmissionPublisher {

    private final KafkaPublishService publishService;

    public void publish(FeedSubmissionEvent event) {
        String key = event.farmId() != null
                ? event.farmId().toString()
                : event.submissionId().toString();
        publishService.publish(FeedSubmissionKafkaConfig.STAGING_TOPIC, key, event);
    }
}