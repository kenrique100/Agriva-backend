package com.agriva.feeding.ai;

import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.repository.FeedFormulationForecastLineRepository;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true")
public class AiForecastRequestConsumer {

    private final FeedFormulationForecastRepository forecastRepo;
    private final FeedFormulationForecastLineRepository lineRepo;
    private final FeedAiOrchestrator orchestrator;
    private final FeedJsonSerializer jsonSerializer;
    private final ObjectMapper objectMapper;

    @SuppressWarnings("unused")
    @KafkaListener(
            topics = FeedAiRequestKafkaConfig.STAGING_TOPIC,
            groupId = FeedAiRequestKafkaConfig.STAGING_CONSUMER_GROUP,
            containerFactory = "feedAiRequestKafkaListenerContainerFactory")
    @Transactional
    public void onRequest(
            @Payload FeedAiRequestEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        if (event == null || event.forecastId() == null || event.farmId() == null) {
            log.warn("Skipping malformed AI request (partition={}, offset={})",
                    partition, offset);
            return;
        }

        FeedFormulationForecast forecast = forecastRepo
                .findByIdAndFarmIdLive(event.forecastId(), event.farmId())
                .orElse(null);
        if (forecast == null) {
            log.warn("AI request for unknown forecast {} on farm {} (partition={}, offset={})",
                    event.forecastId(), event.farmId(), partition, offset);
            return;
        }

        if (isTerminal(forecast.getStatus())) {
            log.info("AI request for forecast {} skipped — already in terminal status {} "
                            + "(partition={}, offset={})",
                    forecast.getId(), forecast.getStatus(), partition, offset);
            return;
        }

        forecast.setStatus(AiForecastStatus.PROCESSING);
        forecastRepo.save(forecast);

        FeedAiContext ctx;
        try {
            ctx = objectMapper.readValue(forecast.getRequestSnapshot(), FeedAiContext.class);
        } catch (Exception e) {
            markFailed(forecast, "Failed to deserialize AI context: " + e.getMessage());
            log.error("AI forecast {} failed to deserialize request context",
                    forecast.getId(), e);
            return;
        }

        try {
            FeedAiOrchestrator.FeedAiResult result = orchestrator.generate(ctx);

            deleteExistingLines(forecast.getId());
            persistLines(forecast.getId(), result.proposal());

            forecast.setResponseSnapshot(jsonSerializer.serialize(result.proposal()));
            forecast.setValidationResult(jsonSerializer.serialize(result.validationErrors()));
            forecast.setStatus(result.valid()
                    ? AiForecastStatus.VALIDATED
                    : AiForecastStatus.GENERATED);
            forecast.setGeneratedAt(LocalDateTime.now());
            forecast.setErrorDetails(null);
            forecastRepo.save(forecast);

            log.info("AI forecast {} generated asynchronously — status={} (lines={})",
                    forecast.getId(), forecast.getStatus(),
                    result.proposal().ingredientLines().size());
        } catch (Exception e) {
            markFailed(forecast, e.getMessage());
            log.error("AI forecast {} failed: {}", forecast.getId(), e.getMessage(), e);
        }
    }

    private static boolean isTerminal(AiForecastStatus status) {
        return status == AiForecastStatus.VALIDATED
                || status == AiForecastStatus.GENERATED
                || status == AiForecastStatus.APPROVED
                || status == AiForecastStatus.REJECTED
                || status == AiForecastStatus.PRODUCED;
    }

    private void markFailed(FeedFormulationForecast forecast, String message) {
        forecast.setStatus(AiForecastStatus.FAILED);
        forecast.setErrorDetails(message);
        forecastRepo.save(forecast);
    }

    private void deleteExistingLines(UUID forecastId) {
        List<FeedFormulationForecastLine> existing =
                lineRepo.findByForecastIdOrderByInclusionPercentDesc(forecastId);
        if (!existing.isEmpty()) {
            lineRepo.deleteAll(existing);
        }
    }

    private void persistLines(UUID forecastId, FeedAiProposal proposal) {
        List<FeedFormulationForecastLine> lines = new ArrayList<>();
        for (var line : proposal.ingredientLines()) {
            UUID ingredientId;
            try {
                ingredientId = UUID.fromString(line.ingredientId());
            } catch (IllegalArgumentException e) {
                log.warn("Skipping AI line with malformed ingredientId: {}", line.ingredientId());
                continue;
            }
            lines.add(FeedFormulationForecastLine.builder()
                    .forecastId(forecastId)
                    .ingredientId(ingredientId)
                    .inclusionPercent(line.inclusionPercent())
                    .aiExplanation(line.reason())
                    .build());
        }
        lineRepo.saveAll(lines);
    }
}