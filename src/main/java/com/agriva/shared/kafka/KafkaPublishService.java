package com.agriva.shared.kafka;

import com.agriva.shared.exception.KafkaUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaPublishService {

    private static final long SEND_TIMEOUT_SECONDS = 10L;

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @CircuitBreaker(name = "kafkaProducer", fallbackMethod = "publishFallback")
    public void publish(String topic, String key, Object payload) {
        try {

            kafkaTemplate.send(topic, key, payload)
                    .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaUnavailableException(
                    "Kafka publish interrupted for topic " + topic, e);
        } catch (ExecutionException | TimeoutException e) {
            throw new KafkaUnavailableException(
                    "Kafka publish failed for topic " + topic + ": " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unused")
    private void publishFallback(String topic, String key, Object payload, Throwable t) {
        log.error("Kafka circuit OPEN — rejected publish to {} key={}: {}",
                topic, key, t.getMessage());
        throw new KafkaUnavailableException(
                "Kafka is currently unavailable, please retry later", t);
    }
}