package com.agriva.feeding.kafka.submission;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class FeedSubmissionConsumer {

    private final List<FeedSubmissionHandler> handlers;

    @SuppressWarnings("unused")
    @KafkaListener(
            topics = FeedSubmissionKafkaConfig.STAGING_TOPIC,
            groupId = FeedSubmissionKafkaConfig.STAGING_CONSUMER_GROUP,
            containerFactory = "feedSubmissionKafkaListenerContainerFactory")
    public void onSubmission(
            @Payload FeedSubmissionEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        if (event == null || event.type() == null || event.submissionId() == null) {
            log.warn("Skipping malformed feed submission (partition={}, offset={})",
                    partition, offset);
            return;
        }

        FeedSubmissionHandler handler = handlers.stream()
                .filter(h -> h.type() == event.type())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No FeedSubmissionHandler registered for type " + event.type()));

        log.info("Dispatching {} submission {} (partition={}, offset={})",
                event.type(), event.submissionId(), partition, offset);

        try {
            handler.handle(event);
        } catch (Exception e) {
            log.error("Handler for {} failed on submission {}: {}",
                    event.type(), event.submissionId(), e.getMessage(), e);
            throw e;
        }
    }
}