package com.agriva.feeding.ai;

import com.agriva.shared.kafka.KafkaPublishService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class FeedAiRequestPublisher {

    private final KafkaPublishService publishService;

    public void publish(FeedAiRequestEvent event) {
        String key = event.farmId() != null
                ? event.farmId().toString()
                : event.forecastId().toString();
        publishService.publish(FeedAiRequestKafkaConfig.STAGING_TOPIC, key, event);
    }
}