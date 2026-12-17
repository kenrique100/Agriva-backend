package com.agriva.feeding.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.KafkaConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class FeedAiRequestKafkaConfig {

    public static final String STAGING_TOPIC = "agriva.feeding.ai.forecast.request";
    public static final String STAGING_DLQ_TOPIC = "agriva.feeding.ai.forecast.request.dlq";
    public static final String STAGING_CONSUMER_GROUP = "agriva-feeding-ai-forecast-request-consumer";

    private final KafkaConnectionDetails kafkaConnectionDetails;

    @Value("${agriva.kafka.concurrency:3}")
    private int concurrency;

    public FeedAiRequestKafkaConfig(KafkaConnectionDetails kafkaConnectionDetails) {
        this.kafkaConnectionDetails = kafkaConnectionDetails;
    }

    @Bean
    public NewTopic feedAiRequestStagingTopic() {
        return TopicBuilder.name(STAGING_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic feedAiRequestStagingDlqTopic() {
        return TopicBuilder.name(STAGING_DLQ_TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    public DefaultKafkaConsumerFactory<String, FeedAiRequestEvent> feedAiRequestConsumerFactory(
            ObjectMapper objectMapper) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                kafkaConnectionDetails.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, STAGING_CONSUMER_GROUP);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);

        JsonDeserializer<FeedAiRequestEvent> jsonDeserializer =
                new JsonDeserializer<>(FeedAiRequestEvent.class, objectMapper, false);
        jsonDeserializer.addTrustedPackages("com.agriva.*", "java.util", "java.time");

        ErrorHandlingDeserializer<FeedAiRequestEvent> valueDeserializer =
                new ErrorHandlingDeserializer<>(jsonDeserializer);

        return new DefaultKafkaConsumerFactory<>(
                props,
                new StringDeserializer(),
                valueDeserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, FeedAiRequestEvent>
    feedAiRequestKafkaListenerContainerFactory(
            ObjectMapper objectMapper,
            DefaultErrorHandler handler) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, FeedAiRequestEvent>();
        factory.setConsumerFactory(feedAiRequestConsumerFactory(objectMapper));
        factory.setConcurrency(concurrency);
        factory.setCommonErrorHandler(handler);
        return factory;
    }
}