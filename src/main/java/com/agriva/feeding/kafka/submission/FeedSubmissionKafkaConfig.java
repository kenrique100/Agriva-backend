package com.agriva.feeding.kafka.submission;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class FeedSubmissionKafkaConfig {

    public static final String STAGING_TOPIC = "agriva.feeding.submission.staging";
    public static final String STAGING_DLQ_TOPIC = "agriva.feeding.submission.staging.dlq";
    public static final String STAGING_CONSUMER_GROUP = "agriva-feeding-submission-staging-consumer";

    @Bean
    public NewTopic feedSubmissionStagingTopic() {
        return TopicBuilder.name(STAGING_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic feedSubmissionStagingDlqTopic() {
        return TopicBuilder.name(STAGING_DLQ_TOPIC).partitions(1).replicas(1).build();
    }
}