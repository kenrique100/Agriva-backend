package com.agriva.shared.kafka;

import com.agriva.shared.exception.KafkaUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

/**
 * Serializes the payload via the KafkaTemplate's configured JsonSerializer.
 *
 * <p>DO NOT pre-serialize the payload to byte[] here. The producer factory
 * (KafkaProducerConfig) builds its ProducerFactory from
 * KafkaProperties.buildProducerProperties(), which picks up
 * spring.kafka.producer.value-serializer=JsonSerializer from
 * application.yml / application-docker.yml. That JsonSerializer performs
 * the one-and-only JSON encode.
 *
 * <p>Pre-serializing here causes double-encoding: the JsonSerializer receives
 * a byte[] and Jackson encodes it as a base64 JSON string, so the wire
 * format is {"eyJzdWIi..."} — a base64 string, not the expected JSON object.
 * The consumer's JsonDeserializer then throws MismatchedInputException,
 * ErrorHandlingDeserializer marks the record as failed, and DefaultErrorHandler
 * routes it to DLQ without ever invoking the listener.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaPublishService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @CircuitBreaker(name = "kafkaProducer", fallbackMethod = "publishFallback")
    public void publish(String topic, String key, Object payload) {
        // Hand the raw POJO to the template. Its JsonSerializer does the
        // single JSON encode and adds the __TypeId__ header.
        kafkaTemplate.send(topic, key, payload);
    }

    @SuppressWarnings("unused")
    private void publishFallback(String topic, String key, Object payload, Throwable t) {
        log.error("Kafka circuit OPEN — rejected publish to {} key={}: {}",
                topic, key, t.getMessage());
        throw new KafkaUnavailableException(
                "Kafka is currently unavailable, please retry later", t);
    }
}